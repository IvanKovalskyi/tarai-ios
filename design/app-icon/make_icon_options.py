import math
G1="#F3E2B3"; G2="#C9A45C"
def defs():
    return f'''<defs>
<radialGradient id="bg" cx="50%" cy="42%" r="75%"><stop offset="0" stop-color="#2A2C5A"/><stop offset="0.6" stop-color="#14163A"/><stop offset="1" stop-color="#090A1C"/></radialGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{G1}"/><stop offset="1" stop-color="{G2}"/></linearGradient>
<filter id="glow" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="14" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>
</defs>'''
def stars(seed=3,n=40):
    import random; r=random.Random(seed); s=""
    for _ in range(n):
        x,y=r.uniform(40,984),r.uniform(40,984); rad=r.choice([1.5,2,2.5,3.5])
        s+=f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{rad}" fill="#fff" opacity="{r.uniform(.25,.7):.2f}"/>'
    return s
def star4(cx,cy,R,r):
    pts=[]
    for i in range(8):
        a=math.pi/4*i-math.pi/2; rr=R if i%2==0 else r
        pts.append(f"{cx+rr*math.cos(a):.1f},{cy+rr*math.sin(a):.1f}")
    return f'<polygon points="{" ".join(pts)}" fill="url(#gold)"/>'
def rays(cx,cy,r1,r2,n,w=6,skip=None):
    s=""
    for i in range(n):
        a=2*math.pi*i/n
        L=r2 if i%2==0 else r1+(r2-r1)*0.55
        s+=f'<line x1="{cx+r1*math.cos(a):.1f}" y1="{cy+r1*math.sin(a):.1f}" x2="{cx+L*math.cos(a):.1f}" y2="{cy+L*math.sin(a):.1f}" stroke="url(#gold)" stroke-width="{w}" stroke-linecap="round"/>'
    return s
def eye(cx,cy,w,h,sw=22):
    return f'''<path d="M{cx-w},{cy} Q{cx},{cy-h*2} {cx+w},{cy} Q{cx},{cy+h*2} {cx-w},{cy} Z" fill="#0E1030" stroke="url(#gold)" stroke-width="{sw}" stroke-linejoin="round"/>
<circle cx="{cx}" cy="{cy}" r="{h*0.95}" fill="url(#gold)"/><circle cx="{cx}" cy="{cy}" r="{h*0.42}" fill="#0E1030"/><circle cx="{cx+h*0.25}" cy="{cy-h*0.28}" r="{h*0.16}" fill="{G1}"/>'''
def svg(body): return f'<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">{defs()}<rect width="1024" height="1024" fill="url(#bg)"/>{stars()}{body}</svg>'
# A: eye in sun rays
A=svg(f'<g filter="url(#glow)">{rays(512,520,250,380,32,8)}<circle cx="512" cy="520" r="215" fill="none" stroke="url(#gold)" stroke-width="10"/>{eye(512,520,170,70)}</g>{star4(512,150,40,10)}')
# B: tarot card with eye and crescent
B=svg(f'''<g filter="url(#glow)"><rect x="292" y="152" width="440" height="720" rx="40" fill="#11133A" stroke="url(#gold)" stroke-width="20"/>
<rect x="330" y="190" width="364" height="644" rx="22" fill="none" stroke="url(#gold)" stroke-width="5" opacity=".7"/>
<path d="M455,300 A70,70 0 1,0 455,420 A55,55 0 1,1 455,300 Z" transform="translate(57,0) rotate(-90 455 360)" fill="url(#gold)"/>
{rays(512,560,120,170,24,6)}{eye(512,560,120,48,16)}{star4(512,745,30,8)}</g>''')
# C: crescent cradling eye
C=svg(f'''<g filter="url(#glow)"><path d="M512,170 A340,340 0 1,0 512,850 A290,290 0 1,1 512,170 Z" transform="rotate(-90 512 510) translate(0,0)" fill="url(#gold)"/>
{eye(512,470,175,72)}{star4(512,250,46,12)}{star4(330,330,18,5)}{star4(694,330,18,5)}</g>''')
for n,s in [("A",A),("B",B),("C",C)]: open(f"{n}.svg","w").write(s)
