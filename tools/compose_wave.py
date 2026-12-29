"""Generate Wintr Wave's three original looping soundscapes with numpy and ffmpeg."""
import subprocess
from pathlib import Path
import numpy as np

out = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
out.mkdir(exist_ok=True)
sr, seconds = 32000, 60
n = seconds * sr
rng = np.random.default_rng(132)
t = np.arange(n) / sr
tau = 2*np.pi

def breeze(low, high):
    freqs = np.fft.rfftfreq(n, 1/sr)
    filt = np.minimum(1, freqs/low)**2 / (1 + (freqs/high)**3)
    v = np.fft.irfft(np.fft.rfft(rng.standard_normal(n))*filt)
    return v / v.std()

def soundscape(name):
    mix = np.zeros((n,2))
    def add(start, note, length, volume, pan, attack, decay):
        u = t[:round(length*sr)]
        idx = (round(start*sr)+np.arange(len(u)))%n
        x = tau*440*2**((note-69)/12)*u
        signal = (np.sin(x) + .36*np.sin(1.002*x) + .18*np.sin(2.001*x+.2) + .08*np.sin(3*x))
        env = np.minimum(1,u/attack)**1.5 * np.exp(-decay*u) * np.minimum(1,(length-u)/1.3)**2
        mix[idx] += (volume*signal*env)[:,None] * np.sqrt((1-pan,pan))
    def weather(left,right,gain,cycles):
        center = breeze(left,right)
        for channel in range(2):
            mask = .7+.16*np.sin(tau*t*cycles/60+channel*.4)+.14*np.sin(tau*t*7/60)
            mix[:,channel] += gain*mask*(center+.5*breeze(left,right))*mask
    if name=="polar":
        weather(100,480,.045,3)
        for i, chord in enumerate([(38,57,61,64),(35,54,57,62),(31,55,59,62),(33,52,59,64)]):
            for j,note in enumerate(chord):
                add(i*15+j*.42,note,22,.135 if j==0 else .058,[.52,.28,.67,.40][j],5,.102)
            for k,step in enumerate([2,3,1,2]):
                add(i*15+2.25+k*3.25,chord[step]+12,9,.044, .24+.17*k, .075,.46)
    if name=="rain":
        weather(70,390,.028,5)
        weather(550,3600,.039,2)
        for _ in range(2350):
            st = rng.integers(n)
            u = t[:2400]
            drop = np.sin(tau*(rng.uniform(300,1300)+u*2800)*u)*np.exp(-u*rng.uniform(100,300))*np.minimum(1,u*950)
            mix[(st+np.arange(len(u)))%n,rng.integers(2)] += drop*rng.uniform(.004,.048)
    if name=="station":
        weather(65,200,.032,5)
        for i in range(20):
            root,third=[(41,4),(40,3),(38,3),(36,4)][i%4]
            add(i*3,root,4,.098,.47,.055,.65)
            for k,p in enumerate([third,7,12,19,12,7]):
                if (i+k)%7:
                    add(i*3+.5*k,p+root+12,4,.045,.32+.33*(k%2),.016,1.27)
            if i%2==0:
                add(i*3+1.5,root+26,7,.035,.42,1.2,.25)
    mix -= mix.mean(axis=0)
    mix *= min(.70/np.max(np.abs(mix)), .087/np.sqrt(np.mean(mix**2)))
    subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(sr),"-ac","2","-i","pipe:0","-c:a","libvorbis","-q:a","3",str(out/("wave_"+name+".ogg"))], input=mix.astype("<f4").tobytes(),check=True)
    print(name, np.max(np.abs(mix)), np.sqrt(np.mean(mix**2)))
for name in ("polar","rain","station"):
    soundscape(name)
