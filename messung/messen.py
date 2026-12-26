# Wie schnell wandelt ffmpeg um, je nach Zahl der Encoder-Fäden, gleichzeitigen Videos und Auslastung?
import subprocess, time, sys, os
FF = sys.argv[1]; P = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'probe.mp4')
NUL = 'NUL' if os.name == 'nt' else '/dev/null'
def bef(n, cpu, b=576):
    return [FF, '-hide_banner', '-loglevel', 'error', '-y', '-nostdin', '-threads', '2', '-i', P, '-map', '0:v:0?', '-map', '0:a:0?', '-c:v', 'libvpx', '-deadline', 'realtime',
            '-cpu-used', str(cpu), '-lag-in-frames', '0', '-b:v', '1600k', '-maxrate', '3200k', '-bufsize', '3200k', '-g', '90', '-vf', "scale=%d:-2" % b, '-row-mt', '1', '-threads', str(n),
            '-c:a', 'libopus', '-b:a', '96k', '-ac', '2', '-ar', '48000', '-f', 'webm', '-cluster_time_limit', '250', '-flush_packets', '1', NUL]
print('Kerne:', os.cpu_count(), flush=True)
for last in (0, os.cpu_count(), 2 * os.cpu_count()):
    lp = [subprocess.Popen([sys.executable, '-c', 'while True: pass']) for _ in range(last)]
    try:
        for gleich in (1, 4):
            for cpu in (8, 14):
                z = []
                for n in (1, 2, 4):
                    t = time.time(); ps = [subprocess.Popen(bef(n, cpu)) for _ in range(gleich)]; ende = []
                    for p in ps:
                        try: p.wait(max(1, 70 - (time.time() - t)))
                        except subprocess.TimeoutExpired: p.kill()
                    d = time.time() - t
                    z.append('%d Faden: %s' % (n, '%.2fx' % (12 / d) if d < 69 else '<0.17x'))
                print('%2d fremde Rechner, %d Video(s) zugleich, cpu-used %2d:  %s' % (last, gleich, cpu, '   '.join(z)), flush=True)
    finally:
        for x in lp: x.kill()
