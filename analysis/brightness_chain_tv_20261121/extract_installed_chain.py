import subprocess
import os

dexdump = r"C:\PhilcoOS\.toolchain\android-sdk\build-tools\35.0.0\dexdump.exe"
tv_dir = r"C:\PhilcoOS\analysis\installed_tv_20170531"

fw_dex = os.path.join(tv_dir, "framework.classes.dex")
services_dex = os.path.join(tv_dir, "services.classes.dex")
tsb_dex = os.path.join(tv_dir, "TSB_Tv.classes.dex")

def extract_methods_from_dex(dex_path, target_class, target_methods):
    cmd = [dexdump, "-d", dex_path]
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, errors="replace")
    
    in_class = False
    in_method = False
    current_method_name = ""
    current_lines = []
    results = {}
    
    for line in proc.stdout:
        if "Class descriptor" in line:
            if target_class in line:
                in_class = True
            else:
                in_class = False
            continue
        
        if not in_class:
            continue
            
        if "name          :" in line:
            m = line.strip().split("'")[1] if "'" in line else ""
            if m in target_methods:
                in_method = True
                current_method_name = m
                current_lines = [line]
            else:
                in_method = False
            continue
            
        if in_method:
            current_lines.append(line)
            if "positions     :" in line or "locals        :" in line or "catches       :" in line:
                pass
            if line.strip() == "":
                # end of method block
                results[current_method_name] = "".join(current_lines)
                in_method = False
    return results

print("=== 1. TvManager in framework.classes.dex ===")
fw_res = extract_methods_from_dex(fw_dex, "Landroid/app/TvManager;", ["getBrightness", "setBrightness", "getBacklight", "setBacklight"])
for k, v in fw_res.items():
    print(f"--- Method: {k} ---")
    print(v)

print("=== 2. ITvManager$Stub$Proxy in framework.classes.dex ===")
proxy_res = extract_methods_from_dex(fw_dex, "Landroid/app/ITvManager$Stub$Proxy;", ["getBrightness", "setBrightness", "getBacklight", "setBacklight"])
for k, v in proxy_res.items():
    print(f"--- Method: {k} ---")
    print(v)

print("=== 3. TvManagerService in services.classes.dex ===")
srv_res = extract_methods_from_dex(services_dex, "Lcom/android/server/tv/TvManagerService;", ["getBrightness", "setBrightness", "getBacklight", "setBacklight"])
for k, v in srv_res.items():
    print(f"--- Method: {k} ---")
    print(v)

print("=== 4. PictureSettingFragment listeners in TSB_Tv.classes.dex ===")
ps4_res = extract_methods_from_dex(tsb_dex, "Lcom/tsb/tv/fragment/menu/pic/PictureSettingFragment$4;", ["onValueChanged"])
for k, v in ps4_res.items():
    print(f"--- PictureSettingFragment$4 (Brightness): {k} ---")
    print(v)

ps2_res = extract_methods_from_dex(tsb_dex, "Lcom/tsb/tv/fragment/menu/pic/PictureSettingFragment$2;", ["onValueChanged"])
for k, v in ps2_res.items():
    print(f"--- PictureSettingFragment$2 (Backlight): {k} ---")
    print(v)
