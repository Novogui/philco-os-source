// PhilcoPreview.exe - preview desktop do UI real do PhilcoOS.
//
// Roda o MESMO motor de render do Android Studio (layoutlib) sobre as classes
// Java do app e mostra o resultado numa janela que se atualiza sozinha quando
// voce salva um .java. Sem emulador, sem TV, sem APK.
//
//   PhilcoPreview.exe [caminho/do/layout.xml] [LARGURA ALTURA]
//
// Compilacao (offline, com o csc do .NET Framework 4):
//   csc.exe /nologo /target:winexe /platform:x64 /optimize+ PhilcoPreview.cs
//     /r:System.Windows.Forms.dll /r:System.Drawing.dll
using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.Threading;
using System.Text;
using System.Windows.Forms;

namespace PhilcoPreview
{
    internal static class Cfg
    {
        public const string Root = "C:/PhilcoOS";
        public const string Java = Root + "/.toolchain/jdk17/jdk-17.0.21+9/bin/java.exe";
        public const string PsExe = "C:/Windows/System32/WindowsPowerShell/v1.0/powershell.exe";
        public const string Out = Root + "/tools/preview/out";
        public const string Src = Root + "/source/philco-home/src";
        public const string LogFile = Root + "/tools/preview/preview.log";

        public static string Classpath()
        {
            string b = Root + "/source/philco-home/build/intermediates";
            return string.Join(";", new[] {
                Root + "/.toolchain/android-studio/android-studio/plugins/android/lib/layoutlib-api.jar",
                Root + "/.toolchain/android-studio/android-studio/plugins/design-tools/lib/layoutlib.jar",
                Out + "/kxml2.jar",
                Out,
                b + "/compile_and_runtime_not_namespaced_r_class_jar/debug/processDebugResources/R.jar",
                // classpath por DIRETORIO de classes: sem passo de "jar". O javac grava os
                // .class direto em out/appclasses, e a JVM carrega de la.
                Out + "/appclasses",
                Root + "/.toolchain/android-studio/android-studio/lib/lib.jar"
            });
        }
    }

    internal static class Run
    {
        internal static void PvLog(string s)
        {
            try
            {
                File.AppendAllText(Cfg.LogFile,
                    DateTime.Now.ToString("HH:mm:ss") + " " + s + Environment.NewLine);
            }
            catch { }
        }

        public static int Java(string args, out string stderr)
        {
            var psi = new ProcessStartInfo
            {
                FileName = Cfg.Java,
                Arguments = "-Xmx768m -Dfile.encoding=UTF-8 -cp \"" + Cfg.Classpath() + "\" " + args,
                UseShellExecute = false,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                CreateNoWindow = true,
                WorkingDirectory = Cfg.Out
            };
            using (Process p = Process.Start(psi))
            {
                // Leitura assincrona: ReadToEnd() antes do WaitForExit() causaria
                // deadlock se o render enchesse o buffer do pipe (64 KB).
                StringBuilder so = new StringBuilder();
                StringBuilder se = new StringBuilder();
                p.OutputDataReceived += (s, e) => { if (e.Data != null) lock (so) so.AppendLine(e.Data); };
                p.ErrorDataReceived += (s, e) => { if (e.Data != null) lock (se) se.AppendLine(e.Data); };
                p.BeginOutputReadLine();
                p.BeginErrorReadLine();

                if (!p.WaitForExit(180000))
                {
                    try { p.Kill(); } catch { }
                    PvLog("[java] TIMEOUT");
                    stderr = "timeout";
                    return -1;
                }
                p.WaitForExit(5000);
                p.CancelOutputRead();
                p.CancelErrorRead();

                stderr = se.Length > 0 ? se.ToString() : so.ToString();
                PvLog("[java] exit=" + p.ExitCode);
                return p.ExitCode;
            }
        }

        public static int BuildClasses()
        {
            // Compila as fontes do app com javac direto para out/appclasses (sem jar).
            // Equivale ao tools/preview/build-classes.ps1, mas sem powershell
            // intermediario (evita travar o redirect no cmd/powershell).
            string sdk = Cfg.Root + "/.toolchain/android-sdk/platforms/android-35";
            string jdk = Cfg.Root + "/.toolchain/jdk17/jdk-17.0.21+9";
            string src = Cfg.Root + "/source/philco-home/src";
            string rjar = Cfg.Root + "/source/philco-home/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/debug/processDebugResources/R.jar";
            string consc = Cfg.Root + "/.toolchain/gradle-home/caches/8.9/transforms/8b7758cd10957d86dd47485f5aa387d1/transformed/conscrypt-android-2.5.2-runtime.jar";
            string classesDir = Cfg.Out + "/appclasses";

            try
            {
                if (Directory.Exists(classesDir)) Directory.Delete(classesDir, true);
                Directory.CreateDirectory(classesDir);

                List<string> files = new List<string>();
                foreach (string d in new[] { src + "/com", src + "/debug/java" })
                    if (Directory.Exists(d))
                        foreach (string f in Directory.GetFiles(d, "*.java", SearchOption.AllDirectories))
                            files.Add(f);
                PvLog("[build] " + files.Count + " fontes");

                // lista em arquivo: evita estourar a linha de comando
                string listFile = Cfg.Out + "/javac-list.txt";
                File.WriteAllLines(listFile, files.ToArray());

                int rc = Exec(jdk + "/bin/javac.exe",
                    "-encoding UTF-8 -nowarn -source 8 -target 8 -cp \"" + sdk + "/android.jar;" + consc + ";" + rjar +
                    "\" -d \"" + classesDir + "\" @" + listFile, 180000);
                if (rc != 0) { PvLog("[build] javac rc=" + rc); return rc; }

                // SEM passo de jar: o classpath aponta para o diretorio de classes.
                return rc;
            }
            catch (Exception ex) { PvLog("[build] excecao: " + ex.Message); return 1; }
        }

private static int Exec(string file, string args, int timeoutMs)
        {
            var psi = new ProcessStartInfo
            {
                FileName = file,
                Arguments = args,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                WorkingDirectory = Cfg.Out
            };
            using (Process p = Process.Start(psi))
            {
                // Leitura ASSINCRONA (BeginOutputReadLine/BeginErrorReadLine):
                // ler depois do WaitForExit causaria deadlock se o filho enchesse
                // o buffer do pipe (64 KB). Assim drenamos continuamente.
                StringBuilder so = new StringBuilder();
                StringBuilder se = new StringBuilder();
                p.OutputDataReceived += (s, e) => { if (e.Data != null) lock (so) so.AppendLine(e.Data); };
                p.ErrorDataReceived += (s, e) => { if (e.Data != null) lock (se) se.AppendLine(e.Data); };
                p.BeginOutputReadLine();
                p.BeginErrorReadLine();

                if (!p.WaitForExit(timeoutMs))
                {
                    try { p.Kill(); } catch { }
                    PvLog("[exec] TIMEOUT " + file);
                    return -1;
                }
                // garante que os handlers assincronos terminem
                p.WaitForExit(5000);
                p.CancelOutputRead();
                p.CancelErrorRead();

                string both = (so.ToString() + se.ToString()).Trim();
                if (both.Length > 0) PvLog("[exec] rc=" + p.ExitCode + " " + both);
                return p.ExitCode;
            }
        }
    }

    internal sealed class Preview : Form
    {
        private readonly Label _status;
        private readonly PictureBox _picture;
        private readonly string _layout;
        private readonly int _w, _h;
        private readonly System.Windows.Forms.Timer _debounce;
        private readonly object _lock = new object();
        private bool _busy;

        public Preview(string layout, int w, int h)
        {
            _layout = layout; _w = w; _h = h;
            Text = "PhilcoOS Preview  (" + Path.GetFileName(layout) + ")";
            ClientSize = new Size(1000, 600);
            MinimumSize = new Size(320, 200);
            BackColor = Color.FromArgb(10, 12, 17);
            StartPosition = FormStartPosition.CenterScreen;
            Font = new Font("Segoe UI", 9f);

            _picture = new PictureBox
            {
                Dock = DockStyle.Fill,
                SizeMode = PictureBoxSizeMode.Zoom,
                BackColor = Color.Transparent
            };
            _status = new Label
            {
                Dock = DockStyle.Bottom,
                Height = 24,
                ForeColor = Color.FromArgb(150, 160, 180),
                BackColor = Color.FromArgb(16, 19, 26),
                TextAlign = ContentAlignment.MiddleLeft,
                Padding = new Padding(8, 0, 0, 0),
                Text = "iniciando..."
            };
            Controls.Add(_picture);
            Controls.Add(_status);

            // 300 ms agrupa os multiplos Changed de um mesmo save sem atrasar perceb�vel.
        _debounce = new System.Windows.Forms.Timer { Interval = 300 };
            _debounce.Tick += delegate { _debounce.Stop(); RefreshNow(); };

            foreach (string dir in new[] { Cfg.Src + "/com", Cfg.Src + "/debug/java" })
            {
                if (!Directory.Exists(dir)) continue;
                var fsw = new FileSystemWatcher(dir)
                {
                    IncludeSubdirectories = true,
                    Filter = "*.java",
                    EnableRaisingEvents = true
                };
                fsw.NotifyFilter = NotifyFilters.LastWrite | NotifyFilters.FileName | NotifyFilters.Size;
                fsw.Changed += OnAny;
                fsw.Created += OnAny;
                fsw.Deleted += OnAny;
                fsw.Renamed += OnAny;
            }
        }

        private void OnAny(object s, FileSystemEventArgs e)
        {
            if (String.IsNullOrEmpty(e.Name) || !e.Name.ToLower().EndsWith(".java")) return;
            Kick();
        }

        private void Kick()
        {
            try { BeginInvoke((Action)delegate { _debounce.Stop(); _debounce.Start(); }); }
            catch { }
        }

        public void RefreshNow()
        {
            lock (_lock)
            {
                if (_busy) return;
                _busy = true;
            }
            try
            {
                string png = Path.Combine(Cfg.Out, "preview.png");
                int bc = Run.BuildClasses();
                if (bc != 0) { SetStatus("javac falhou (veja preview.log)"); }
                else
                {
                    string err;
                    if (Run.Java(String.Format("PhilcoPreview \"{0}\" \"{1}\" {2} {3}",
                            _layout, png, _w, _h), out err) != 0)
                    {
                        SetStatus(FirstLine(err));
                    }
                    else if (File.Exists(png))
                    {
                        string tmp = png + "." + DateTime.Now.Ticks + ".tmp";
                        File.Copy(png, tmp, true);
                        using (Image img = Image.FromFile(tmp))
                        {
                            Image old = _picture.Image;
                            _picture.Image = new Bitmap(img);
                            if (old != null) old.Dispose();
                        }
                        File.Delete(tmp);
                        SetStatus("ok " + DateTime.Now.ToString("HH:mm:ss") + "   " + Path.GetFileName(_layout));
                    }
                    else SetStatus("sem png");
                }
            }
            catch (Exception ex) { SetStatus(ex.Message); }
            finally
            {
                lock (_lock) { _busy = false; }
                GC.Collect();
            }
        }

        private static string FirstLine(string s)
        {
            if (String.IsNullOrEmpty(s)) return "erro desconhecido";
            s = s.Replace("\r", "").Trim();
            int i = s.IndexOf('\n');
            if (i >= 0) s = s.Substring(0, i);
            return s.Length > 140 ? s.Substring(0, 140) + "..." : s;
        }

        private void SetStatus(string text)
        {
            if (InvokeRequired) { try { BeginInvoke((Action)delegate { _status.Text = text; }); } catch { } }
            else _status.Text = text;
        }

        [STAThread]
        internal static void Main(string[] args)
        {
            string layout = (args.Length > 0 && !args[0].StartsWith("-"))
                ? args[0]
                : Cfg.Src + "/debug/res/layout/preview_aurora_dynamic_bar.xml";
            int w = 1280, h = 720;
            if (args.Length > 2)
            {
                Int32.TryParse(args[args.Length - 2], out w);
                Int32.TryParse(args[args.Length - 1], out h);
            }

            Run.PvLog("[main] iniciando, layout=" + layout);
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Preview f = new Preview(layout, w, h);
            f.Load += delegate
            {
                Run.PvLog("[main] Load");
                new Thread((ThreadStart)delegate
                {
                    try
                    {
                        Run.PvLog("[main] thread");
                        f.Invoke((Action)delegate { Run.PvLog("[main] invoke"); f.RefreshNow(); });
                    }
                    catch (Exception ex) { Run.PvLog("[main] erro: " + ex); }
                }) { IsBackground = true }.Start();
            };
            Application.Run(f);
        }
        }
}
