import os, sys, tarfile, zipfile, io, struct, re

img_path = r'C:\PhilcoOS\original\PH42F10DSGWAVA8GB.img'

print('===============================================================')
print('STAGE 1: AUDIT OF OTAUPDATE.APK AND PROPOSED REMOVABLE PACKAGES')
print('===============================================================')

def parse_axml_strings(data):
    if len(data) < 32:
        return []
    magic, size = struct.unpack('<II', data[:8])
    if magic != 0x00080003:
        return []
    sp_type, sp_size, sp_count, style_count, flags, str_start, style_start = struct.unpack('<IIIIIII', data[8:36])
    is_utf8 = bool(flags & (1 << 8))
    offsets = struct.unpack(f'<{sp_count}I', data[36:36 + sp_count*4])
    base = 8 + str_start
    strings = []
    for off in offsets:
        idx = base + off
        if is_utf8:
            u16len = data[idx]
            idx += 1
            if u16len & 0x80:
                idx += 1
            u8len = data[idx]
            idx += 1
            if u8len & 0x80:
                idx += 1
            s = data[idx:idx+u8len].decode('utf-8', errors='ignore')
        else:
            u16len = struct.unpack('<H', data[idx:idx+2])[0]
            idx += 2
            if u16len & 0x8000:
                idx += 2
            s = data[idx:idx + u16len*2].decode('utf-16le', errors='ignore')
        strings.append(s)
    return strings

with tarfile.open(img_path, 'r') as outer:
    f_sys = outer.extractfile('package4/system.emmc.tar')
    with tarfile.open(fileobj=f_sys, mode='r') as sys_tar:
        
        # 1. Audit OTAupdate in depth
        f_ota = sys_tar.extractfile('priv-app/OTAupdate.apk')
        with zipfile.ZipFile(io.BytesIO(f_ota.read())) as z_ota:
            m_strings = parse_axml_strings(z_ota.read('AndroidManifest.xml'))
            dex = z_ota.read('classes.dex')
            dex_strs = [s.decode('ascii', errors='ignore') for s in re.findall(b'[\x20-\x7e]{4,}', dex)]
            
            print('[OTAupdate.apk]')
            print('  Manifest strings count:', len(m_strings))
            print('  Manifest sample:', m_strings[:20])
            endpoints = [s for s in dex_strs if 'http://' in s or 'https://' in s]
            print('  Endpoints in DEX:', set(endpoints))
            prop_checks = [s for s in dex_strs if 'ro.' in s or 'persist.' in s]
            print('  System properties checked:', set(prop_checks))

        # 2. Audit all other candidate APKs
        candidates = [
            'app/LancherProject2995.apk',
            'priv-app/QjyBrowser.apk',
            'priv-app/aptoide.apk',
            'app/LatinIME.apk',
            'app/SelfTest.apk',
            'priv-app/OneClickCleaner.apk',
            'priv-app/TeleService.apk',
            'app/TelephonyProvider.apk',
            'priv-app/CalendarProvider.apk',
            'priv-app/ContactsProvider.apk',
            'app/com.cvte.keyservice.apk',
            'app/TSB_Tv.apk',
            'app/SourceMenu.apk',
            'priv-app/RTKSettings.apk',
            'priv-app/RTK_engineer_menu.apk'
        ]
        
        for cand in candidates:
            try:
                f_c = sys_tar.extractfile(cand)
                with zipfile.ZipFile(io.BytesIO(f_c.read())) as z_c:
                    strs = parse_axml_strings(z_c.read('AndroidManifest.xml'))
                    pkg = 'unknown'
                    for s in strs:
                        if '.' in s and not s.startswith('android.') and not s.startswith('http') and len(s) < 60:
                            pkg = s
                            break
                    receivers = [s for s in strs if 'Receiver' in s or 'BOOT_COMPLETED' in s]
                    services = [s for s in strs if 'Service' in s]
                    providers = [s for s in strs if 'Provider' in s and not 'android.permission' in s]
                    native_libs = [n for n in z_c.namelist() if n.startswith('lib/')]
                    print(f'\n[{cand}]')
                    print(f'  Package: {pkg}')
                    print(f'  Receivers ({len(receivers)}): {receivers[:5]}')
                    print(f'  Services ({len(services)}): {services[:5]}')
                    print(f'  Providers ({len(providers)}): {providers[:5]}')
                    print(f'  Bundled Native Libs ({len(native_libs)}): {native_libs}')
            except Exception as e:
                print(f'Error reading {cand}: {e}')

print('\n===============================================================')
print('STAGE 2: ELF DYNAMIC DEPENDENCIES (TvServer, HALs, DirectVO)')
print('===============================================================')

def parse_elf_needed(data):
    if len(data) < 52 or data[:4] != b'\x7fELF':
        return []
    is_64 = (data[4] == 2)
    endian = '<' if data[5] == 1 else '>'
    if is_64:
        return [] # we are 32-bit ARM
    e_type, e_machine, e_version, e_entry, e_phoff, e_shoff, e_flags, e_ehsize, e_phentsize, e_phnum, e_shentsize, e_shnum, e_shstrndx = struct.unpack_from(f'{endian}HHIIIIIHHHHHH', data, 16)
    
    # Read section headers
    shstr_hdr = data[e_shoff + e_shstrndx * e_shentsize : e_shoff + (e_shstrndx + 1) * e_shentsize]
    shstr_off, shstr_size = struct.unpack_from(f'{endian}II', shstr_hdr, 16)
    shstrtab = data[shstr_off : shstr_off + shstr_size]
    
    dynstr = b''
    dynamic_off = 0
    dynamic_size = 0
    for i in range(e_shnum):
        sh = data[e_shoff + i * e_shentsize : e_shoff + (i + 1) * e_shentsize]
        sh_name, sh_type, sh_flags, sh_addr, sh_offset, sh_size = struct.unpack_from(f'{endian}IIIIII', sh, 0)
        name = shstrtab[sh_name:].split(b'\x00')[0].decode('ascii', errors='ignore')
        if name == '.dynstr':
            dynstr = data[sh_offset : sh_offset + sh_size]
        elif name == '.dynamic':
            dynamic_off = sh_offset
            dynamic_size = sh_size
            
    needed = []
    if dynamic_off and dynstr:
        num_dyn = dynamic_size // 8
        for i in range(num_dyn):
            d_tag, d_val = struct.unpack_from(f'{endian}II', data, dynamic_off + i * 8)
            if d_tag == 1: # DT_NEEDED
                libname = dynstr[d_val:].split(b'\x00')[0].decode('ascii', errors='ignore')
                needed.append(libname)
    return needed

with tarfile.open(img_path, 'r') as outer:
    f_sys = outer.extractfile('package4/system.emmc.tar')
    with tarfile.open(fileobj=f_sys, mode='r') as sys_tar:
        binaries_to_check = [
            'rtk_rootfs/usr/local/bin/TvServer',
            'rtk_rootfs/usr/local/bin/RootApp',
            'lib/libdirectvo.so',
            'lib/librpccore.so',
            'lib/libRtkFramework.so',
            'lib/hw/audio.primary.rtd298x.so',
            'vendor/lib/hw/gralloc.rtd298x.so',
            'vendor/lib/hw/hwcomposer.rtd298x.so'
        ]
        for b_name in binaries_to_check:
            try:
                b_file = sys_tar.extractfile(b_name)
                b_data = b_file.read()
                needed = parse_elf_needed(b_data)
                print(f'\n[{b_name}] (Size: {len(b_data)} bytes)')
                print(f'  DT_NEEDED ({len(needed)}): {needed}')
            except Exception as e:
                print(f'Error reading {b_name}: {e}')

print('\n===============================================================')
print('STAGE 3: TAR METADATA INSPECTION (package4/system.emmc.tar)')
print('===============================================================')

with tarfile.open(img_path, 'r') as outer:
    f_sys = outer.extractfile('package4/system.emmc.tar')
    with tarfile.open(fileobj=f_sys, mode='r') as sys_tar:
        sample_members = [
            sys_tar.getmember('bin/sh'),
            sys_tar.getmember('bin/toolbox'),
            sys_tar.getmember('lib/libc.so'),
            sys_tar.getmember('build.prop'),
            sys_tar.getmember('etc/init.tvserver.sh'),
            sys_tar.getmember('rtk_rootfs/usr/local/bin/TvServer')
        ]
        for m in sample_members:
            print(f'\nMember: {m.name}')
            print(f'  Type: {m.type} (isreg={m.isreg()}, issym={m.issym()}, isdir={m.isdir()})')
            if m.issym():
                print(f'  Link target: {m.linkname}')
            print(f'  Mode: {oct(m.mode)}')
            print(f'  UID:GID: {m.uid}:{m.gid} ({m.uname}:{m.gname})')
            print(f'  Size: {m.size} bytes')
            print(f'  MTime: {m.mtime}')
            print(f'  Pax headers: {m.pax_headers}')
