// PhilcoDeploy.exe - deploy e inspecao da TV Philco (WinForms, offline).
//
// Compilacao (offline, com o csc do .NET Framework 4):
//   csc.exe /nologo /target:winexe /platform:x64 /optimize+ PhilcoDeploy.cs
//     /r:System.Windows.Forms.dll /r:System.Drawing.dll
//
// REGRAS DURAS (nao quebre):
//  - NUNCA assembleDebug: a assinatura difere da instalada e a troca exigiria
//    uninstall, que APAGA dados do app.
//  - Screenshot: adb shell screencap + adb pull. NUNCA exec-out (KitKat corrompe binario).
//  - Fix input perms: chmod DIRETO, sem "su -c" (adb shell ja eh root nesta TV).
//  - Processos: UseShellExecute=false + BeginOutputReadLine/BeginErrorReadLine.
//    NUNCA ReadToEnd() antes de WaitForExit (deadlock por buffer cheio).
//  - Matar SOMENTE PIDs que este programa criou.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace PhilcoDeploy
{
    internal static class Cfg
    {
        public const string Root = "C:/PhilcoOS";
        public const string Adb = Root + "/.toolchain/android-sdk/platform-tools/adb.exe";
        public const string Module = Root + "/source/philco-home";
        public const string Gradlew = Module + "/gradlew.bat";
        public const string Apk = Module + "/build/outputs/apk/release/philco-home-release.apk";
        public const string DeployDir = Root + "/tools/deploy";
        public const string ShotsDir = Root + "/tools/deploy/shots";
        public const string LogFile = Root + "/tools/deploy/deploy.log";
        public const string CfgFile = Root + "/tools/deploy/deploy.cfg";
        public const string AdbTemp = Root + "/.tmp-adb";
        public const string JavaHome = Root + "/.toolchain/jdk17/jdk-17.0.21+9";
        public const string GradleHome = Root + "/.toolchain/gradle-home";
        public const string AndroidHome = Root + "/.toolchain/android-sdk";

        public const string Package = "com.philco.ultra777.home";
        public const string Activity = Package + "/.MainActivity";
        public const int ExpectedSdk = 19;

        // Tags do app para o filtro do logcat.
        public static readonly string[] AppTags = { "PhilcoUltra777", "PhilcoOS", "PhilcoDeploy", "MusicPlayback" };
    }

    internal static class Run
    {
        internal static void Log(string s)
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(Cfg.LogFile));
                File.AppendAllText(Cfg.LogFile, DateTime.Now.ToString("HH:mm:ss") + " " + s + Environment.NewLine);
            }
            catch (Exception ex)
            {
                // Nunca engolir: no 1o ciclo real (17:30) o deploy.log nao foi gravado e o
                // catch vazio escondeu o motivo. Fallback preserva o rastro e registra a causa.
                try
                {
                    File.AppendAllText(Path.Combine(Path.GetTempPath(), "philco-deploy-fallback.log"),
                        DateTime.Now.ToString("HH:mm:ss") + " [FALLBACK " + Cfg.LogFile + ": " + ex.Message + "] " + s + Environment.NewLine);
                }
                catch { }
            }
        }

        internal static ProcessStartInfo Base(string file, string args)
        {
            var psi = new ProcessStartInfo
            {
                FileName = file,
                Arguments = args,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true
            };
            return psi;
        }

        /// <summary>adb: garante TEMP/TMP proprios (a TV/rede as vezes reclamam).</summary>
        internal static ProcessStartInfo AdbPsi(string args)
        {
            var psi = Base(Cfg.Adb, args);
            try
            {
                Directory.CreateDirectory(Cfg.AdbTemp);
                psi.EnvironmentVariables["TEMP"] = Cfg.AdbTemp;
                psi.EnvironmentVariables["TMP"] = Cfg.AdbTemp;
            }
            catch { }
            return psi;
        }

        /// <summary>gradle assembleRelease com o ambiente da toolchain.</summary>
        internal static ProcessStartInfo GradlePsi()
        {
            var psi = Base("cmd.exe", "/c gradlew.bat assembleRelease -q");
            psi.WorkingDirectory = Cfg.Module;
            psi.EnvironmentVariables["JAVA_HOME"] = Cfg.JavaHome;
            psi.EnvironmentVariables["GRADLE_USER_HOME"] = Cfg.GradleHome;
            psi.EnvironmentVariables["ANDROID_HOME"] = Cfg.AndroidHome;
            psi.EnvironmentVariables["ANDROID_SDK_ROOT"] = Cfg.AndroidHome;
            try
            {
                Directory.CreateDirectory(Cfg.AdbTemp);
                psi.EnvironmentVariables["TEMP"] = Cfg.AdbTemp;
                psi.EnvironmentVariables["TMP"] = Cfg.AdbTemp;
            }
            catch { }
            return psi;
        }

        /// <summary>
        /// Executa um comando curto e devolve (exitCode, stdout, stderr).
        /// Leitura assincrona: sem ReadToEnd() antes de WaitForExit.
        /// </summary>
        internal static int Exec(ProcessStartInfo psi, int timeoutMs, out string stdout, out string stderr)
        {
            StringBuilder so = new StringBuilder();
            StringBuilder se = new StringBuilder();
            string cmdName = Path.GetFileName(psi.FileName ?? "?");
            string cmdArgs = psi.Arguments ?? "";
            if (cmdArgs.Length > 70) cmdArgs = cmdArgs.Substring(0, 70) + "...";
            Log("[run ] " + cmdName + " " + cmdArgs);
            using (Process p = Process.Start(psi))
            {
                p.OutputDataReceived += (s, e) => { if (e.Data != null) lock (so) so.AppendLine(e.Data); };
                p.ErrorDataReceived += (s, e) => { if (e.Data != null) lock (se) se.AppendLine(e.Data); };
                p.BeginOutputReadLine();
                p.BeginErrorReadLine();

                bool finished = p.WaitForExit(timeoutMs);
                if (!finished)
                {
                    try { p.Kill(); } catch { }
                    stdout = so.ToString();
                    stderr = se.ToString() + Environment.NewLine + "[TIMEOUT]";
                    Log("[exec] TIMEOUT " + psi.FileName);
                    return -1;
                }
                p.WaitForExit(5000);
                p.CancelOutputRead();
                p.CancelErrorRead();
                stdout = so.ToString();
                stderr = se.ToString();
                Log("[exec] rc=" + p.ExitCode + " " + psi.FileName);
                return p.ExitCode;
            }
        }

        internal static int Adb(string args, int timeoutMs, out string stdout, out string stderr)
        {
            return Exec(AdbPsi(args), timeoutMs, out stdout, out stderr);
        }
    }

    internal sealed class MainForm : Form
    {
        // --- controles ---
        private readonly TextBox _ipBox;
        private readonly Button _btnConnect;
        private readonly Label _status;
        private readonly Button _btnDeploy;
        private readonly Button _btnLogcatStart;
        private readonly Button _btnLogcatStop;
        private readonly Button _btnLogcatClear;
        private readonly TextBox _log;
        private readonly Button _btnShot;
        private readonly PictureBox _picture;
        private readonly Label _shotHint;
        private readonly Button _btnInputPerms;
        private readonly Button _btnBackup;
        private readonly Button _btnRestore;
        private readonly CheckBox _chkWatch;
        private readonly Label _buildInfo;

        // --- estado ---
        private readonly List<int> _pids = new List<int>();   // SOMENTE PIDs proprios
        private Process _logcat;
        private FileSystemWatcher[] _watchers;
        private readonly System.Windows.Forms.Timer _debounce;
        private volatile bool _busy;

        public MainForm()
        {
            // Titulo curto: o longo era truncado pela barra do Windows em 1024 px.
            Text = "Philco Deploy";
            ClientSize = new Size(1024, 680);
            MinimumSize = new Size(760, 480);
            Font = new Font("Segoe UI", 9f);
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Color.FromArgb(18, 20, 26);

            // ---------- linha 1: IP + conectar + status ----------
            _ipBox = new TextBox { Left = 12, Top = 12, Width = 150, Text = LoadIp() };
            _ipBox.ForeColor = Color.Black;
            _btnConnect = new Button { Left = 168, Top = 11, Width = 90, Text = "Conectar" };
            _btnConnect.Click += OnConnect;
            _status = new Label
            {
                Left = 266,
                Top = 15,
                Width = 400,
                ForeColor = Color.FromArgb(150, 200, 255),
                Text = "status: (nao verificado)"
            };
            Controls.Add(_ipBox);
            Controls.Add(_btnConnect);
            Controls.Add(_status);

            // ---------- linha 2: deploy + build info ----------
            _btnDeploy = new Button
            {
                Left = 12,
                Top = 46,
                Width = 190,
                Height = 34,
                Text = "Build + Instalar + Abrir"
            };
            _btnDeploy.Click += OnDeploy;
            _buildInfo = new Label
            {
                Left = 210,
                Top = 54,
                Width = 460,
                ForeColor = Color.FromArgb(170, 170, 180),
                Text = "release (assinatura philco-release.jks)"
            };
            Controls.Add(_btnDeploy);
            Controls.Add(_buildInfo);

            // ---------- linha 3: logcat ----------
            _btnLogcatStart = new Button { Left = 12, Top = 90, Width = 110, Text = "Logcat ON" };
            _btnLogcatStart.Click += OnLogcatStart;
            _btnLogcatStop = new Button { Left = 128, Top = 90, Width = 110, Text = "Logcat OFF" };
            _btnLogcatStop.Click += OnLogcatStop;
            _btnLogcatClear = new Button { Left = 244, Top = 90, Width = 110, Text = "Limpar" };
            _btnLogcatClear.Click += delegate { _log.Clear(); };
            Controls.Add(_btnLogcatStart);
            Controls.Add(_btnLogcatStop);
            Controls.Add(_btnLogcatClear);

            // ---------- linha 4: screenshot + input perms + watch ----------
            _btnShot = new Button { Left = 12, Top = 124, Width = 130, Text = "Screenshot" };
            _btnShot.Click += OnShot;
            _btnInputPerms = new Button { Left = 148, Top = 124, Width = 130, Text = "Fix input perms" };
            _btnInputPerms.Click += OnInputPerms;
            _btnBackup = new Button { Left = 284, Top = 124, Width = 130, Text = "Backup APK" };
            _btnBackup.Click += OnBackup;
            _btnRestore = new Button { Left = 420, Top = 124, Width = 130, Text = "Restaurar" };
            _btnRestore.Click += OnRestore;
            _chkWatch = new CheckBox
            {
                Left = 560,
                Top = 128,
                Width = 240,
                ForeColor = Color.FromArgb(200, 200, 210),
                Text = "Watch mode (recompila ao salvar)"
            };
            _chkWatch.CheckedChanged += OnWatchToggled;
            Controls.Add(_btnShot);
            Controls.Add(_btnInputPerms);
            Controls.Add(_btnBackup);
            Controls.Add(_btnRestore);
            Controls.Add(_chkWatch);

            // ---------- log ----------
            _log = new TextBox
            {
                Left = 12,
                Top = 162,
                Width = 500,
                Height = 500,
                Multiline = true,
                ScrollBars = ScrollBars.Vertical,
                ReadOnly = true,
                BackColor = Color.FromArgb(10, 12, 16),
                ForeColor = Color.FromArgb(210, 215, 225),
                Font = new Font("Consolas", 8.5f)
            };
            Controls.Add(_log);

            // ---------- picture ----------
            _picture = new PictureBox
            {
                Left = 524,
                Top = 162,
                Width = 488,
                Height = 500,
                SizeMode = PictureBoxSizeMode.Zoom,
                BackColor = Color.FromArgb(8, 9, 12),
                BorderStyle = BorderStyle.FixedSingle
            };
            Controls.Add(_picture);

            // Placeholder: sem ele o painel fica um quadrado preto sem explicacao.
            _shotHint = new Label
            {
                Left = 524,
                Top = 162,
                Width = 488,
                Height = 500,
                ForeColor = Color.FromArgb(90, 100, 115),
                BackColor = Color.FromArgb(8, 9, 12),
                TextAlign = ContentAlignment.MiddleCenter,
                Text = "screenshot aparece aqui\r\n(botão Screenshot)"
            };
            Controls.Add(_shotHint);
            _shotHint.BringToFront();

            // ---------- debounce do watch (500 ms) ----------
            _debounce = new System.Windows.Forms.Timer { Interval = 500 };
            _debounce.Tick += delegate { _debounce.Stop(); DeployAsync(false); };

            Directory.CreateDirectory(Cfg.ShotsDir);
        }

        // ================================================================

        private static string LoadIp()
        {
            try
            {
                if (File.Exists(Cfg.CfgFile))
                {
                    foreach (var line in File.ReadAllLines(Cfg.CfgFile))
                    {
                        var t = line.Trim();
                        if (t.StartsWith("ip=") && t.Length > 3) return t.Substring(3).Trim();
                    }
                }
            }
            catch { }
            return "192.168.0.71:5555";
        }

        private void SaveIp(string ip)
        {
            try { File.WriteAllText(Cfg.CfgFile, "ip=" + ip + Environment.NewLine); }
            catch { }
        }

        private string Ip() { return _ipBox.Text.Trim(); }

        private void Say(string s)
        {
            if (InvokeRequired) { try { BeginInvoke((Action)delegate { Say(s); }); } catch { } return; }
            _log.AppendText(s + Environment.NewLine);
        }

        private void Status(string s)
        {
            if (InvokeRequired) { try { BeginInvoke((Action)delegate { Status(s); }); } catch { } return; }
            _status.Text = "status: " + s;
        }

        // ---------- 1. conectar + sdk ----------

        private void OnConnect(object sender, EventArgs e)
        {
            string ip = Ip();
            if (string.IsNullOrEmpty(ip)) { Say("IP vazio"); return; }
            SaveIp(ip);
            Say("adb connect " + ip);
            string so, se;
            int rc = Run.Adb("connect " + ip, 30000, out so, out se);
            Say((so + se).Trim());
            if (rc != 0) { Status("falha ao conectar (rc=" + rc + ")"); return; }

            string sdk;
            int rc2 = Run.Adb("shell getprop ro.build.version.sdk", 20000, out sdk, out se);
            sdk = (sdk ?? "").Trim();
            if (rc2 == 0 && !string.IsNullOrEmpty(sdk))
            {
                Status("conectado | sdk=" + sdk
                       + (sdk == Cfg.ExpectedSdk.ToString() ? " (esperado " + Cfg.ExpectedSdk + ")"
                                                            : "  ATENCAO: esperado " + Cfg.ExpectedSdk));
            }
            else
            {
                Status("conectado, sdk desconhecido");
            }
        }

        // ---------- 2. build + install + abrir ----------

        private void OnDeploy(object sender, EventArgs e) { DeployAsync(true); }

        private void DeployAsync(bool openAfter)
        {
            if (_busy) { Say("ocupado, aguarde"); return; }
            _busy = true;
            _btnDeploy.Enabled = false;
            var th = new Thread((ThreadStart)delegate
            {
                try { Deploy(openAfter); }
                catch (Exception ex) { Say("ERRO deploy: " + ex.Message); Run.Log("[deploy] excecao " + ex); }
                finally
                {
                    try { Invoke((Action)delegate { _btnDeploy.Enabled = true; }); } catch { }
                    _busy = false;
                }
            });
            th.IsBackground = true;
            th.Start();
        }

        private void Deploy(bool openAfter)
        {
            string ip = Ip();
            SaveIp(ip);

            // --- 0. registro do que esta mudando (antes de tocar em qualquer coisa) ---
            LogGitDiffStat();

            // --- connect ---
            Say("== adb connect " + ip);
            string so, se;
            Run.Adb("connect " + ip, 30000, out so, out se);
            Say((so + se).Trim());

            // --- 0b. backup do APK instalado ANTES do primeiro install ---
            if (File.Exists(Path.Combine(BackupDir(), ".done")))
            {
                Say("backup: ja feito nesta sessao (marque .done em backup/)");
            }
            else
            {
                Say("== backup do APK instalado (rede de seguranca)");
                string bk = BackupApk(true);
                if (bk == null)
                {
                    if (!AskYesNo("Nao consegui copiar o APK instalado.\n"
                                  + "Continuar SEM backup? Se o install exigir uninstall, os dados serao perdidos."))
                    {
                        Say("usuario abortou por falta de backup");
                        return;
                    }
                }
                else
                {
                    try { Directory.CreateDirectory(BackupDir()); File.WriteAllText(Path.Combine(BackupDir(), ".done"), DateTime.Now.ToString("o")); }
                    catch { }
                }
            }

            // --- build release ---
            Say("== gradle assembleRelease");
            DateTime buildStart = DateTime.Now;
            int rc = Run.Exec(Run.GradlePsi(), 600000, out so, out se);
            string gOut = so + se;
            if (!string.IsNullOrEmpty(gOut.Trim())) Say(gOut.TrimEnd());

            bool apkOk = File.Exists(Cfg.Apk) && File.GetLastWriteTime(Cfg.Apk) >= buildStart.AddSeconds(-5);
            if (rc != 0 || !apkOk)
            {
                Say("BUILD FALHOU (rc=" + rc + ", apkNovo=" + apkOk + ")");
                if (gOut.Contains("Success") || gOut.Contains("SUCCESSFUL"))
                    Say("(gradle reportou Success, mas o APK nao confere - abortando)");
                return;
            }
            Say("BUILD OK (rc=0, APK novo, " + (gOut.Contains("Success") ? "Success no stdout" : " Success nao apareceu com -q") + ")");

            // --- install -r ---
            Say("== adb install -r");
            int irc = Run.Adb("install -r \"" + Cfg.Apk + "\"", 300000, out so, out se);
            string iOut = (so + se).Trim();
            Say(iOut);
            if (iOut.Contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")
                || iOut.Contains("INSTALL_FAILED_ALREADY_EXISTS")
                || iOut.Contains("INSTALL_FAILED_DUPLICATE_PERMISSION"))
            {
                if (AskYesNo("Assinatura incompativel. Desinstalar o app antigo?\n"
                             + "ISTO APAGA OS DADOS do app na TV."))
                {
                    Say("== adb uninstall (autorizado pelo usuario)");
                    int urc = Run.Adb("uninstall " + Cfg.Package, 120000, out so, out se);
                    Say((so + se).Trim());
                    if (urc != 0) { Say("uninstall falhou (rc=" + urc + ")"); return; }
                    Say("== adb install (apos uninstall)");
                    irc = Run.Adb("install \"" + Cfg.Apk + "\"", 300000, out so, out se);
                    Say((so + se).Trim());
                }
                else
                {
                    Say("usuario NAO autorizou uninstall - abortando");
                    return;
                }
            }

            if (!iOut.Contains("Success"))
            {
                Say("INSTALL NAO confirmou Success (rc=" + irc + ") - abortando");
                return;
            }
            Say("INSTALL OK");

            if (openAfter) StartApp();
        }

        private void StartApp()
        {
            Say("== am force-stop");
            string so, se;
            Run.Adb("shell am force-stop " + Cfg.Package, 30000, out so, out se);
            Say("== am start " + Cfg.Activity);
            int rc = Run.Adb("shell am start -n " + Cfg.Activity, 60000, out so, out se);
            Say((so + se).Trim());
            Say(rc == 0 ? "ABERTO" : "start rc=" + rc);
        }

        private bool AskYesNo(string msg)
        {
            try
            {
                object res = Invoke((Func<bool>)delegate
                {
                    DialogResult r = MessageBox.Show(this, msg, "Philco Deploy",
                        MessageBoxButtons.YesNo, MessageBoxIcon.Warning);
                    return r == DialogResult.Yes;
                });
                return (res is bool) && (bool)res;
            }
            catch { return false; }
        }

        // ---------- 3. logcat ao vivo ----------

        private void OnLogcatStart(object sender, EventArgs e)
        {
            if (_logcat != null && !_logcat.HasExited) { Say("logcat ja rodando"); return; }
            try
            {
                // limpa o buffer ANTES do start
                string so, se;
                Run.Adb("logcat -c", 20000, out so, out se);

                var psi = Run.AdbPsi("logcat -v time");
                _logcat = Process.Start(psi);
                _pids.Add(_logcat.Id);
                _logcat.OutputDataReceived += OnLogcatLine;
                _logcat.ErrorDataReceived += OnLogcatLine;
                _logcat.BeginOutputReadLine();
                _logcat.BeginErrorReadLine();
                _logcat.EnableRaisingEvents = true;
                Say("logcat ON (FATAL/AndroidRuntime + tags do app)");
                Run.Log("[logcat] iniciado pid=" + _logcat.Id);
            }
            catch (Exception ex) { Say("logcat falhou: " + ex.Message); }
        }

        private void OnLogcatStop(object sender, EventArgs e)
        {
            StopLogcat();
        }

        private void StopLogcat()
        {
            var p = _logcat;
            _logcat = null;
            if (p == null) return;
            try
            {
                if (!p.HasExited)
                {
                    p.Kill();               // PID proprio, criado por este programa
                    Run.Log("[logcat] morto pid=" + p.Id);
                }
                p.Dispose();
            }
            catch { }
            Say("logcat OFF");
        }

        private void OnLogcatLine(object sender, DataReceivedEventArgs e)
        {
            if (string.IsNullOrEmpty(e.Data)) return;
            string line = e.Data;
            if (MatchesFilter(line)) Say(line);
        }

        private static bool MatchesFilter(string line)
        {
            if (line.IndexOf("FATAL", StringComparison.OrdinalIgnoreCase) >= 0) return true;
            if (line.IndexOf("AndroidRuntime", StringComparison.OrdinalIgnoreCase) >= 0) return true;
            foreach (var tag in Cfg.AppTags)
                if (line.IndexOf(tag, StringComparison.OrdinalIgnoreCase) >= 0) return true;
            return false;
        }

        // ---------- 4. screenshot ----------

        private void OnShot(object sender, EventArgs e)
        {
            if (_busy) { Say("ocupado"); return; }
            _busy = true;
            _btnShot.Enabled = false;
            var th = new Thread((ThreadStart)delegate
            {
                try { Shot(); }
                catch (Exception ex) { Say("screenshot falhou: " + ex.Message); }
                finally
                {
                    try { Invoke((Action)delegate { _btnShot.Enabled = true; }); } catch { }
                    _busy = false;
                }
            });
            th.IsBackground = true;
            th.Start();
        }

        private void Shot()
        {
            string so, se;
            Say("== screencap -p /sdcard/s.png");
            int rc = Run.Adb("shell screencap -p /sdcard/s.png", 60000, out so, out se);
            if (rc != 0) { Say("screencap rc=" + rc + " " + (so + se).Trim()); return; }

            string name = "s-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + ".png";
            string dst = Path.Combine(Cfg.ShotsDir, name);
            int prc = Run.Adb("pull /sdcard/s.png \"" + dst + "\"", 60000, out so, out se);
            Say((so + se).Trim());
            if (prc != 0 || !File.Exists(dst)) { Say("pull falhou"); return; }

            try
            {
                long len = new FileInfo(dst).Length;
                Invoke((Action)delegate
                {
                    Image old = _picture.Image;
                    _picture.Image = Image.FromFile(dst);
                    if (old != null) old.Dispose();
                    _shotHint.Visible = false;   // placeholder só antes do 1º shot
                });
                Say("shot salvo: " + dst + " (" + len + " B)");
                Run.Log("[shot] " + dst + " " + len + " B");
            }
            catch (Exception ex) { Say("exibir falhou: " + ex.Message); }
        }

        // ---------- 5. fix input perms ----------

        private void OnInputPerms(object sender, EventArgs e)
        {
            if (_busy) { Say("ocupado"); return; }
            _busy = true;
            var th = new Thread((ThreadStart)delegate
            {
                string so, se;
                foreach (var dev in new[] { "event3", "event4" })
                {
                    Say("== chmod 777 /dev/input/" + dev);
                    int rc = Run.Adb("shell chmod 777 /dev/input/" + dev, 30000, out so, out se);
                    string o = (so + se).Trim();
                    if (o.Length > 0) Say(o);
                    Say(rc == 0 ? ("ok " + dev) : ("rc=" + rc + " " + dev));
                }
                _busy = false;
                try { Invoke((Action)delegate { }); } catch { }
            });
            th.IsBackground = true;
            th.Start();
        }

        // ---------- 5b. backup / restauracao do APK instalado ----------

        private string BackupDir() { return Cfg.Root + "/tools/deploy/backup"; }

        /// <summary>
        /// Copia o APK atualmente instalado na TV para tools/deploy/backup/.
        /// Rede de seguranca: se um install futuro exigir uninstall, da para voltar.
        /// pm path -> path em /data/app (pull direto falharia sem root no daemon),
        /// por isso copiamos para /sdcard primeiro (adb shell Eh root nesta TV).
        /// </summary>
        private string BackupApk(bool verbose)
        {
            string so, se;
            int rc = Run.Adb("shell pm path " + Cfg.Package, 30000, out so, out se);
            string out1 = (so + se).Trim();
            string path = null;
            foreach (var line in out1.Split('\n'))
            {
                var t = line.Trim();
                if (t.StartsWith("package:")) { path = t.Substring("package:".Length).Trim(); break; }
            }
            if (string.IsNullOrEmpty(path))
            {
                if (verbose) Say("backup: nao achei pm path (" + out1 + ")");
                return null;
            }
            if (verbose) Say("backup: APK instalado em " + path);

            string name = "philco-home-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + ".apk";
            string dst = Path.Combine(BackupDir(), name);
            Directory.CreateDirectory(BackupDir());

            int crc = Run.Adb("shell cp \"" + path + "\" /sdcard/philco-backup.apk", 60000, out so, out se);
            if (crc != 0) { if (verbose) Say("backup: cp falhou rc=" + crc + " " + (so + se).Trim()); return null; }

            int prc = Run.Adb("pull /sdcard/philco-backup.apk \"" + dst + "\"", 120000, out so, out se);
            if (prc != 0 || !File.Exists(dst)) { if (verbose) Say("backup: pull falhou"); return null; }

            long len = new FileInfo(dst).Length;
            if (verbose) Say("backup salvo: " + dst + " (" + len + " B)");
            Run.Log("[backup] " + dst + " " + len + " B  (de " + path + ")");
            return dst;
        }

        private void OnBackup(object sender, EventArgs e)
        {
            if (_busy) { Say("ocupado"); return; }
            _busy = true;
            var th = new Thread((ThreadStart)delegate
            {
                try { BackupApk(true); }
                catch (Exception ex) { Say("backup falhou: " + ex.Message); }
                finally { _busy = false; }
            });
            th.IsBackground = true;
            th.Start();
        }

        private void OnRestore(object sender, EventArgs e)
        {
            if (_busy) { Say("ocupado"); return; }
            _busy = true;
            var th = new Thread((ThreadStart)delegate
            {
                try
                {
                    string dir = BackupDir();
                    if (!Directory.Exists(dir)) { Say("restaurar: sem backups em " + dir); return; }
                    var last = Directory.GetFiles(dir, "philco-home-*.apk")
                        .OrderByDescending(f => File.GetLastWriteTime(f)).FirstOrDefault();
                    if (last == null) { Say("restaurar: nenhum philco-home-*.apk"); return; }

                    Say("== restaurar " + last);
                    string so, se;
                    int rc = Run.Adb("install -r \"" + last + "\"", 300000, out so, out se);
                    string o = (so + se).Trim();
                    Say(o);
                    if (!o.Contains("Success")) { Say("RESTAURE NAO confirmou Success (rc=" + rc + ")"); return; }
                    Say("RESTAURADO - abrindo");
                    StartApp();
                }
                catch (Exception ex) { Say("restaurar falhou: " + ex.Message); }
                finally { _busy = false; }
            });
            th.IsBackground = true;
            th.Start();
        }

        /// <summary>git diff --stat registrado no deploy.log antes do 1o deploy.</summary>
        private void LogGitDiffStat()
        {
            try
            {
                var psi = Run.Base("cmd.exe", "/c git diff --stat");
                psi.WorkingDirectory = Cfg.Root;
                string so, se;
                Run.Exec(psi, 60000, out so, out se);
                string s = (so + se).Trim();
                Run.Log("[git diff --stat antes do deploy]" + Environment.NewLine
                        + (string.IsNullOrEmpty(s) ? "(sem diff)" : s));
                Say("git diff --stat: " + (string.IsNullOrEmpty(s) ? "(sem diff)" : s.Replace("\n", " | ")));
            }
            catch (Exception ex) { Run.Log("[git diff] falhou: " + ex.Message); }
        }

        // ---------- 6. watch mode ----------

        private void OnWatchToggled(object sender, EventArgs e)
        {
            bool on = _chkWatch.Checked;
            if (on)
            {
                SetupWatchers();
                Say("watch ON (debounce 500 ms)");
            }
            else
            {
                TearDownWatchers();
                Say("watch OFF");
            }
        }

        private void SetupWatchers()
        {
            TearDownWatchers();
            var list = new List<FileSystemWatcher>();
            foreach (var dir in new[] { Cfg.Module + "/src/com", Cfg.Module + "/res" })
            {
                if (!Directory.Exists(dir)) continue;
                try
                {
                    var fsw = new FileSystemWatcher(dir)
                    {
                        IncludeSubdirectories = true,
                        EnableRaisingEvents = true,
                        NotifyFilter = NotifyFilters.LastWrite | NotifyFilters.FileName | NotifyFilters.Size
                    };
                    fsw.Filter = "*.*";
                    fsw.Changed += OnAnyFile;
                    fsw.Created += OnAnyFile;
                    fsw.Renamed += OnAnyFile;
                    list.Add(fsw);
                }
                catch { }
            }
            _watchers = list.ToArray();
        }

        private void TearDownWatchers()
        {
            if (_watchers == null) return;
            foreach (var w in _watchers)
            {
                try { w.EnableRaisingEvents = false; w.Dispose(); } catch { }
            }
            _watchers = null;
        }

        private void OnAnyFile(object sender, FileSystemEventArgs e)
        {
            string n = e.Name == null ? "" : e.Name.ToLower();
            if (!(n.EndsWith(".java") || n.EndsWith(".xml"))) return;
            try { Invoke((Action)delegate { _debounce.Stop(); _debounce.Start(); }); } catch { }
        }

        // ---------- ciclo de vida ----------

        protected override void OnFormClosed(FormClosedEventArgs e)
        {
            StopLogcat();
            TearDownWatchers();
            base.OnFormClosed(e);
        }

        protected override void OnLoad(EventArgs e)
        {
            base.OnLoad(e);
            // sdk automatico no start (best-effort; pode estar offline)
            var th = new Thread((ThreadStart)delegate
            {
                try
                {
                    string so, se;
                    int rc = Run.Adb("connect " + Ip(), 25000, out so, out se);
                    if (rc != 0) { Status("offline (connect rc=" + rc + ")"); return; }
                    int rc2 = Run.Adb("shell getprop ro.build.version.sdk", 20000, out so, out se);
                    string sdk = (so ?? "").Trim();
                    if (rc2 == 0 && !string.IsNullOrEmpty(sdk))
                    {
                        Status("conectado | sdk=" + sdk
                            + (sdk == Cfg.ExpectedSdk.ToString() ? " (esperado)" : " ATENCAO"));
                    }
                    else Status("conectado, sdk desconhecido");
                }
                catch { Status("offline"); }
            });
            th.IsBackground = true;
            th.Start();
        }
    }

    internal static class Program
    {
        [STAThread]
        internal static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new MainForm());
        }
    }
}