"""Uygulamayı öykünücüde açar, çıktı akışını dener, ekran görüntüsü ve günlük bırakır."""
import re, subprocess, time, sys
def sh(*a, **k): return subprocess.run(['adb', *a], capture_output=True, **k).stdout
n = 0
def resim(ad):
    global n; n += 1
    open(f'deneme/{n:02d}-{ad}.png', 'wb').write(sh('exec-out', 'screencap', '-p'))
def agac():
    sh('shell', 'uiautomator', 'dump', '/sdcard/u.xml'); return sh('exec-out', 'cat', '/sdcard/u.xml').decode('utf8', 'ignore')
def bas(yazi, bekle=2, dene=6):
    for _ in range(dene):
        for m in re.finditer(r'<node [^>]*?>', agac()):
            d = m.group(0)
            t = re.search(r' text="([^"]*)"', d).group(1); c = re.search(r'content-desc="([^"]*)"', d).group(1)
            if re.fullmatch(yazi, t) or re.fullmatch(yazi, c):
                x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', d).groups())
                sh('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(bekle); print('bastı', yazi); return True
        time.sleep(1.5)
    print('BULUNAMADI', yazi); return False
P = 'com.floorbie.app'
sh('shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed'); sh('logcat', '-c'); sh('shell', 'am', 'start', '-W', '-n', P + '/.MainActivity'); time.sleep(12); resim('acilis')
bas('TÜRKÇE', 4); resim('sihirbaz')
for _ in range(3): sh('shell', 'input', 'swipe', '540', '1700', '540', '500', '250'); time.sleep(1)
bas('Başla', 4); resim('plan')
bas('Paylaş'); resim('paylas'); bas('Resim \\(PNG\\).*'); resim('hak'); bas('Reklam izle.*', 12); resim('reklam')
time.sleep(25); resim('reklam-sonu')
open('deneme/reklam.xml', 'w').write(agac())
for x, y in [(1010, 190), (1010, 130), (70, 190), (1010, 70)]:
    if 'com.google.android.gms.ads.AdActivity' not in sh('shell', 'dumpsys', 'activity', 'top').decode('utf8', 'ignore'): break
    if not bas('Close|Close Ad|Kapat|close|Interstitial close button', 4, 1): sh('shell', 'input', 'tap', str(x), str(y)); time.sleep(4)
    resim('kapat')
resim('paylasim'); sh('shell', 'input', 'keyevent', '4'); time.sleep(2)
bas('Kaydet', 3); resim('kaydet'); print(sh('shell', 'ls', '-la', '/sdcard/Download/Floorbie').decode())
print(sh('shell', 'run-as', P, 'cat', 'shared_prefs/hak.xml').decode())
sh('shell', 'input', 'keyevent', '4'); time.sleep(2); resim('geri')
open('deneme/gunluk.txt', 'wb').write(sh('logcat', '-d'))
g = open('deneme/gunluk.txt', errors='ignore').read()
print('ÇÖKME' if 'FATAL EXCEPTION' in g else 'çökme yok')
print('\n'.join(l for l in g.split('\n') if re.search(r'chromium.*(ERROR|CONSOLE)|FATAL|AndroidRuntime|BillingClient|Ads *:', l))[:6000])
