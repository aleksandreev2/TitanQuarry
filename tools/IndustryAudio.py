"""Offline mechanical Foley for Titan. Rebuild with Python, NumPy and FFmpeg (libvorbis)."""
from pathlib import Path
import os
import shutil
import subprocess
import wave
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT/'src/main/resources/assets/titan/sounds/industry'
RATE = 48000
TAU = 2*np.pi
rng = np.random.default_rng(1201)
FFMPEG = os.getenv('FFMPEG') or shutil.which('ffmpeg') or next(
    (ROOT/'.tools/encoder/imageio_ffmpeg/binaries').glob('ffmpeg*.exe'), None)
if not FFMPEG:
    raise SystemExit('Set FFMPEG to an executable with libvorbis support.')


def clock(duration):
    return np.arange(round(RATE*duration))/RATE


def rms(x):
    return np.sqrt(np.mean(x*x))


def band(t, lo, hi):
    # Noise synthesized in circular frequency bins has no filter attack at the seam.
    f = np.fft.rfftfreq(len(t),1/RATE)
    noise = rng.standard_normal(len(f))+1j*rng.standard_normal(len(f))
    shape = 1/np.sqrt((1+(lo/np.maximum(f,1))**10)*(1+(f/hi)**10))
    shape[0] = 0
    x = np.fft.irfft(noise*shape,n=len(t))
    return x/rms(x)


def rotor(t, hz, wobble=.2):
    # Quantise complete turns, never the playback rate or the loop endpoints.
    duration = len(t)/RATE
    return TAU*round(hz*duration)*t/duration + wobble*np.sin(TAU*t/duration)


def envelope(t, start, attack, decay):
    age = np.maximum(t-start, 0)
    return (1-np.exp(-age/attack))*np.exp(-age/decay)


def knock(x, at, pitch, gain, ring=.046):
    # A damped body impact and a much shorter striking edge. Wrap across loop edges.
    t = clock(ring*7)
    body = .95*np.sin(TAU*pitch*t+1.2*np.sin(83*t))
    body += .42*np.sin(TAU*pitch*2.71*t)+.19*np.sin(TAU*pitch*5.26*t)
    pulse = body*envelope(t,0,.001,ring)
    pulse += band(t,550,5350)*envelope(t,0,.0004,.005)*.72
    np.add.at(x,(round(at*RATE)+np.arange(len(t)))%len(x),pulse*gain)


def drive():
    t = clock(4)
    shaft = rotor(t,46.5,.53)+.04*np.sin(rotor(t,8.75))
    mesh = rotor(t,299,.9)+.7*np.sin(shaft)
    x = .34*band(t,61,134)+.19*band(t,210,575)+.066*band(t,720,2220)
    x += .49*np.sin(shaft)+.21*np.sin(shaft*2+.54)+.13*np.sin(shaft*3+.7)
    x += .085*np.sin(mesh)+.04*np.sin(1.0*mesh+shaft*7)
    x *= .87+.1*np.sin(rotor(t,8.75))+.045*np.sin(rotor(t,1.25))
    for i in range(35):
        knock(x,i*4/35,143+rng.uniform(-21,21),.35 if i%3 else .51,.026)
    return x


def drill():
    t = clock(3.2)
    teeth = rotor(t,11.25,.8)+.34*np.sin(rotor(t,2.5))
    bite = (.5+.5*np.sin(teeth))**3
    x = .37*band(t,86,246)+.22*band(t,330,1100)
    x += (.11+.26*bite)*band(t,940,3590)+.032*band(t,3750,7910)
    x *= .74+.23*bite+.115*np.sin(rotor(t,1.25))
    for i in range(85):
        knock(x,rng.uniform(0,3.2),rng.uniform(158,795),rng.uniform(.1,.6),rng.uniform(.008,.034))
    return x


def winch():
    t = clock(2.4)
    roll = rotor(t,118,1.9)+.09*np.sin(rotor(t,5.83))
    x = .29*np.sin(roll)+.12*np.sin(roll*3.0)+.052*np.sin(roll*5)
    x += .21*band(t,75,307)+.22*band(t,460,1040)+.12*band(t,1650,3780)
    x *= .8+.14*np.sin(rotor(t,5.83))+.08*np.sin(rotor(t,1.25))
    for i in range(14):
        knock(x,i*2.4/14,195+i%4*16,.57,.041)
        knock(x,i*2.4/14+.044,450,.20,.022)
    return x


def turbine():
    t = clock(4)
    shaft = rotor(t,402,2.1)+.24*np.sin(rotor(t,4.25))
    return (.09*np.sin(shaft)+.034*np.sin(shaft*3)+.21*band(t,310,1370)
            +.12*band(t,1650,4760)+.12*band(t,91,305))*(.93+.07*np.sin(rotor(t,1.5)))


def lock():
    x = np.zeros(len(clock(.48)))
    knock(x,.009,108,1.1,.049)
    knock(x,.019,611,.38,.041)
    knock(x,.088,183,.77,.032)
    knock(x,.134,904,.16,.03)
    return x


def start():
    t = clock(.94)
    rpm = 29+69*(1-np.exp(-np.maximum(0,t-.08)*6))
    crank = TAU*np.cumsum(rpm)/RATE
    x = (.48*np.sin(crank)+.19*np.sin(crank*3)+.3*band(t,90,440))*envelope(t,.065,.049,.52)
    x += .15*band(t,520,3300)*envelope(t,.095,.012,.26)
    knock(x,.006,150,.9)
    knock(x,.103,78,1.26,.065)
    return x


def vent():
    t = clock(1.27)
    hiss = .26*band(t,380,1210)+.24*band(t,1170,3550)+.078*band(t,3700,7500)
    x = hiss*(envelope(t,.021,.019,.255)+.46*envelope(t,.20,.024,.21))
    x += .21*np.sin(TAU*(31*t+23*(1-np.exp(-t*3))))*envelope(t,.01,.04,.24)
    knock(x,.006,174,.53,.032)
    knock(x,.494,296,.15,.046)
    return x


def breakdown():
    t = clock(1.23)
    coast = TAU*(31*t+35*(1-np.exp(-t*3.5)))
    x = (.28*np.sin(coast)+.14*np.sin(coast*4)+.25*band(t,105,1370))*envelope(t,0,.006,.25)
    for start,base,gain in [(.007,136,.86),(.103,275,.72),(.256,85,1.28),(.32,553,.34),(.52,224,.18)]:
        knock(x,start,base,gain,.074)
    return x


def encode(name, signal, loop):
    x = signal-np.mean(signal)
    x = .86*np.tanh(x/rms(x)*(.134 if loop else .161)/.86)
    if not loop:
        x *= np.minimum(1,np.arange(len(x))/40)*np.minimum(1,np.arange(len(x))[::-1]/1800)
    else:
        # Prefer a naturally quiet join without a periodic fade or silent padding.
        k = np.argmin(np.abs(x)+np.abs(np.roll(x,1))+np.abs(np.roll(x,-1)))
        x = np.roll(x,-k)
    file = OUT/(name+'.ogg')
    command = [str(FFMPEG),'-nostdin','-v','error','-y']
    subprocess.run(command+['-f','f32le','-ar',str(RATE),'-ac','1','-i','pipe:0',
                   '-c:a','libvorbis','-q:a','5','-fflags','+bitexact','-flags:a','+bitexact',str(file)],
                   input=x.astype('<f4').tobytes(),check=True)
    raw = subprocess.check_output(command+['-i',str(file),'-f','f32le','pipe:1'])
    y = np.frombuffer(raw,dtype='<f4')
    assert abs(len(y)-len(x))<=256 and np.max(np.abs(y))<1, name
    seam = abs(y[-1]-y[0])
    if loop:
        assert seam<np.percentile(np.abs(np.diff(y)),99.5), (name,seam)
    print(f'{name:10} {len(y)/RATE:.3f}s  RMS {20*np.log10(rms(y)):.1f} dBFS  peak {np.max(np.abs(y)):.3f}  seam {seam:.4f}')
    return y


def preview(bank):
    # Short stereo audition from the actual decoded mono assets.
    out = np.zeros((12*RATE,2))
    def mix(name,at,gain,pan,length=None,pitch=1):
        original = bank[name]
        n = round(length*RATE if length else len(original)/pitch)
        samples = np.interp(np.arange(n)*pitch,np.arange(len(original)),original,period=len(original))
        if length:
            fade = min(.21,length/3)
            samples *= np.minimum(1,np.minimum(np.arange(n),np.arange(n)[::-1])/(RATE*fade))
        pos = np.linspace(*pan,n) if isinstance(pan,tuple) else np.full(n,pan)
        stereo = np.stack([np.sqrt((1-pos)/2),np.sqrt((1+pos)/2)],axis=1)
        i = round(at*RATE)
        out[i:i+n] += gain*samples[:,None]*stereo

    mix('winch',0,.59,-.22,3.2)
    for i in range(4):
        mix('lock',.64+i*.8,.5,-.25+.13*i,pitch=.98+.02*i)
    mix('start',3.32,.73,-.25)
    mix('drive',3.52,.60,-.24,5.16)
    mix('drill',3.8,.62,(.74,-.18),4.80)
    mix('turbine',5.93,.27,-.15,2.68)
    mix('vent',8.50,.61,-.24)
    mix('winch',9.41,.57,-.21,2.02,.83)
    mix('lock',10.18,.49,-.21,pitch=.92)
    mix('lock',11.35,.52,-.22,pitch=.94)
    file = ROOT/'demo/0.12.0/machinery.wav'
    file.parent.mkdir(parents=True,exist_ok=True)
    with wave.open(str(file),'wb') as wav:
        wav.setparams((2,2,RATE,0,'NONE','not compressed'))
        wav.writeframes((out*(28500/np.max(abs(out)))).astype('<i2').tobytes())


if __name__=='__main__':
    OUT.mkdir(exist_ok=True,parents=True)
    preview({f.__name__:encode(f.__name__,f(),i<4)
             for i,f in enumerate([drive,drill,winch,turbine,start,lock,vent,breakdown])})
