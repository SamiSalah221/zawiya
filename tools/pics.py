"""Makes the app's pictures: one for each thing a person can tap, and the three places (the library, the tree, the fountain).

    python tools/pics.py          writes res/drawable/pic_*.xml, res/drawable/place_*.xml, res/drawable/widget_sky_*.xml and ui/Pic.kt
    python tools/pics.py --look   also writes build/pics.svg, all of them on one sheet

Change a picture here and never in those files. Needs fonttools, for the few letters inside pictures."""
import math,os,re,sys
import xml.etree.ElementTree as ET
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
sys.dont_write_bytecode=True
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES=os.path.join(ROOT,'app/src/main/res/drawable'); FONTS=os.path.join(ROOT,'app/src/main/assets/fonts')

# ---- the pieces, written as small bits of SVG ----
CR='#FFF6E6'; GO='#FFD27A'; DK='#22214A'; INK='#2A1430'; W='#FFFFFF'
o=lambda *x: ''.join(x)
def r_(x,y,w,h,c,rx=0): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{c}"/>'
def p_(d,c,s='none',sw=0): return f'<path d="{d}" fill="{c}" stroke="{s}" stroke-width="{sw}"/>'
def c_(x,y,r,c): return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'
def e_(x,y,a,b,c): return f'<ellipse cx="{x}" cy="{y}" rx="{a}" ry="{b}" fill="{c}"/>'
def ap(x,b,w,h):  # an arch standing at x on the line b
    t=b-h; return f'M{x},{b}V{t+h*.46:.0f}C{x},{t+h*.24:.0f} {x+w*.27:.0f},{t+h*.16:.0f} {x+w/2},{t}C{x+w*.73:.0f},{t+h*.16:.0f} {x+w},{t+h*.24:.0f} {x+w},{t+h*.46:.0f}V{b}Z'
def tx(x,y,s,t,c,f='bold'):  # letters, as outlines, centered on x
    font=TTFont(os.path.join(FONTS,f+'.ttf')); gs=font.getGlyphSet(); k=s/font['head'].unitsPerEm; names=[font.getBestCmap()[ord(q)] for q in t]
    at=x-sum(gs[n].width for n in names)*k/2; d=''
    for n in names:
        pen=SVGPathPen(gs,lambda v: f'{v:.2f}'); gs[n].draw(TransformPen(pen,(k,0,0,-k,at,y))); d+=pen.getCommands(); at+=gs[n].width*k
    return p_(d,c)

# ---- one picture for each thing, 100 by 70, and the color it stands on ----
ph=lambda x=36,c='#8CC4E3': r_(x,6,30,58,DK,6)+r_(x+3.5,12,23,44,c,3)
PIC=dict(
 quran=('#2E7D5B',p_('M22,64L78,46M78,64L22,46','none','#8A5A34',6)+p_('M50,20C39,11 25,10 13,14V46C25,42 39,43 50,52C61,43 75,42 87,46V14C75,10 61,11 50,20Z',CR)+p_('M50,20V52M22,22C30,20 38,22 43,26M22,31C30,29 38,31 43,35M78,22C70,20 62,22 57,26M78,31C70,29 62,31 57,35','none','#C9A86A',2.4)),
 beads=('#A8456F',o(*[c_(50+24*math.cos(math.pi*i/8+1.8),31+22*math.sin(math.pi*i/8+1.8),5.4,GO if i%4 else CR) for i in range(16)])+p_('M45,53L43,67M45,53L48,67','none',CR,3)),
 meal=('#D9652F',p_('M37,18C33,12 41,10 37,4M50,18C46,12 54,10 50,4M63,18C59,12 67,10 63,4','none',CR,3)+p_('M16,30H84C84,50 70,62 50,62S16,50 16,30Z',CR)+r_(12,26,76,7,GO,3.5)),
 work=('#2F7FB5',r_(26,7,42,56,CR,4)+p_('M34,20H58M34,30H58M34,40H50','none','#9DB9CC',3.4)+p_('M58,56L62,43L82,22L90,30L70,51Z',GO)+p_('M58,56L62,43L70,51Z',DK)),
 call=('#1E8A8A',ph(36,'#7FE0C4')+p_('M22,22C16,30 16,40 22,48M78,22C84,30 84,40 78,48','none',CR,4)),
 klass=('#4A5BB0',p_('M50,10L92,28L50,46L8,28Z',CR)+p_('M26,37V52C38,62 62,62 74,52V37L50,48Z','#C7D0F5')+p_('M86,31V50','none',GO,3.5)+c_(86,53,4.5,GO)),
 people=('#B24A5E',c_(28,30,10,'#D9A77F')+c_(72,30,10,'#C48F68')+p_('M10,66C10,48 46,48 46,66Z',GO)+p_('M54,66C54,48 90,48 90,66Z','#8CC4E3')+c_(50,24,12,'#E0B48F')+p_('M28,68C28,44 72,44 72,68Z',CR)),
 sleep=('#3A3F86',c_(80,15,9,GO)+c_(84,12,8,'#3A3F86')+r_(10,22,7,42,CR,3)+r_(14,42,76,14,'#8E9BE0',4)+r_(18,33,24,12,CR,5)+r_(83,40,7,24,CR,3)),
 bag=('#5B8A3A',p_('M24,26H76L72,66H28Z',CR)+p_('M38,30V20C38,8 62,8 62,20V30','none',CR,4.5)+p_('M50,38C58,34 64,42 60,50C57,57 52,58 50,56C48,58 43,57 40,50C36,42 42,34 50,38Z','#D9652F')),
 rug=('#7A4B9A',p_('M26,6H74V64H26Z',GO)+p_('M31,11H69V59H31Z','#5A2F78')+p_(ap(37,57,26,40),CR)+p_('M26,64V69M34,64V69M42,64V69M50,64V69M58,64V69M66,64V69M74,64V69','none',GO,2.4)),
 books=('#8A5A34',o(*[r_(20+i*10,16+(i%3)*5,8,44-(i%3)*5,c,1) for i,c in enumerate(['#FFD27A','#D9652F','#2E7D5B','#FFF6E6','#8CC4E3','#B24A5E'])])+r_(12,60,76,6,CR,2)),
 tree=('#4F8F6B',p_('M50,66V38','none','#5C3B22',7)+c_(50,24,19,'#CDE9B4')+c_(34,34,13,'#CDE9B4')+c_(66,33,14,'#A9D38D')),
 kaaba=('#B98A3A',p_('M26,22L58,14L78,22V58L46,66L26,58Z','#1D1B22')+p_('M46,30V66L26,58V22Z','#2C2933')+p_('M26,31L46,39L78,31V37L46,45L26,37Z',GO)),
 adhan=('#C4822A',r_(40,24,18,42,CR)+p_('M36,24H62V29H36Z',GO)+p_('M42,20C42,12 49,10 49,5C49,10 56,12 56,20Z',CR)+p_('M70,18C76,24 76,32 70,38M79,12C88,22 88,34 79,44M28,18C22,24 22,32 28,38M19,12C10,22 10,34 19,44','none',CR,3.6)),
 masjid=('#2B8C86',p_('M28,64V42C28,28 42,26 52,14C62,26 76,28 76,42V64Z',CR)+r_(14,22,9,42,CR)+p_('M12,22L18.5,8L25,22Z',GO)+p_(ap(44,64,16,24),'#1B625E')+p_('M52,14V6','none',GO,3)),
 home=('#C2574B',p_('M12,36L50,8L88,36','none',CR,7)+p_('M22,34L50,14L78,34V64H22Z',CR)+p_(ap(41,64,18,24),'#8A2F1D')+r_(27,40,9,9,GO,1)+r_(64,40,9,9,GO,1)),
 pin=('#6B57B0',p_('M50,66C38,50 28,42 28,28A22,22 0 0 1 72,28C72,42 62,50 50,66Z',CR)+c_(50,28,9,'#6B57B0')),
 makeup=('#8C5A8F',p_('M28,12H66V60H28Z',GO)+p_(ap(36,56,22,34),CR)+c_(72,48,15,CR)+p_('M72,40V56M64,48H80','none','#8C5A8F',5)),
 calmoon=('#B05B86',r_(22,12,56,52,CR,7)+r_(22,12,56,13,GO,6)+p_('M58,32A14,14 0 1 0 60,54A17,17 0 0 1 58,32Z','#B05B86')),
 reels=('#D1453B',ph(35,'#FFD9D2')+p_('M44,24L58,33L44,42Z','#D1453B')+p_('M20,60L80,10','none',CR,7)),
 ask=('#E09A2B',ph(24,'#FFF6E6')+c_(66,26,20,CR)+p_('M56,42L52,54L66,46Z',CR)+tx(66,35,27,'?','#B06F0E')),
 apps=('#3C8D5A',r_(22,8,24,24,CR,6)+r_(54,8,24,24,GO,6)+r_(22,38,24,24,'#8CC4E3',6)+r_(54,38,24,24,CR,6)+p_('M60,50L65,55L73,45','none','#3C8D5A',4)),
 lock=('#5A3B6E',p_(ap(24,66,52,60),CR)+p_(ap(30,66,40,52),'#3C2350')+r_(40,40,20,16,GO,3)+p_('M44,40V34A6,6 0 0 1 56,34V40','none',GO,3.5)),
 lang=('#2F6FA8',tx(34,48,40,'A',CR)+tx(68,46,38,'ع',GO,'amiri')),
 size=('#A0602C',tx(28,56,28,'A',GO)+tx(64,58,62,'A',CR)),
 loud=('#C98A1E',p_('M22,27H36L54,12V58L36,43H22Z',CR)+p_('M63,24C69,30 69,40 63,46M72,16C84,28 84,42 72,54','none',CR,4.4)),
 save=('#4C7A8F',r_(22,30,56,34,CR,5)+p_('M50,6V42M37,30L50,43L63,30','none',GO,7)),
 period=('#B05B86',r_(22,12,56,52,CR,7)+r_(22,12,56,13,GO,6)+p_('M58,32A14,14 0 1 0 60,54A17,17 0 0 1 58,32Z','#B05B86')),
 drop=('#2389B8',p_('M50,6C62,22 72,34 72,46A22,22 0 0 1 28,46C28,34 38,22 50,6Z','#BFE9FB')+p_('M38,46A12,12 0 0 0 48,58','none',W,4)),
 tick=('#4F8F6B',c_(50,35,26,CR)+p_('M38,36L47,45L63,26','none','#4F8F6B',7)),
)

PIC.update(
 shield=('#8C2F4E',p_('M50,6L76,15V34C76,50 64,60 50,66C36,60 24,50 24,34V15Z',CR)+p_('M39,35L47,43L62,26','none','#8C2F4E',6)),
 read=('#2E6E7A',tx(33,42,34,'ع',GO,'amiri')+tx(66,40,58,'ع',CR,'amiri')),
 addon=('#5B7F2E',r_(20,12,24,24,CR,6)+r_(20,40,24,24,GO,6)+r_(48,40,24,24,CR,6)+p_('M61,10V34M49,22H73','none',GO,7)),
 about=('#3D5AA0',p_(ap(26,66,48,60),CR)+p_('M50,38V56','none','#3D5AA0',7)+c_(50,27,4.4,'#3D5AA0')),
 clock=('#3F7FA5',c_(50,35,29,CR)+p_('M50,18V36L62,43','none',DK,5)+c_(50,35,3.4,GO)),
 dhikr=('#7D4B8E',p_('M71,24A25,25 0 1 0 75,40','none',CR,6)+p_('M60,24H74V10','none',CR,6)+c_(50,36,9,GO)),
 duas=('#2F7A6B',p_('M47,64C34,62 22,50 19,32C18,26 24,24 27,29L32,38V14C32,8 39,8 40,14L42,33C45,36 47,42 47,50Z','#E0B48F')+p_('M53,64C66,62 78,50 81,32C82,26 76,24 73,29L68,38V14C68,8 61,8 60,14L58,33C55,36 53,42 53,50Z','#D9A77F')+p_('M50,4V12M41,6L43,12M59,6L57,12','none',GO,3)),
 minbar=('#8A5A34',p_('M14,64V56H26V48H38V40H50V64Z',CR)+r_(50,30,24,34,CR)+p_(ap(55,64,14,24),'#5B3A22')+p_('M46,30H78L62,8Z',GO)+p_('M14,50L46,28','none',GO,3)),
 voice=('#1F7268',p_('M12,30C22,24 34,24 42,31V60C34,54 22,54 12,59Z',CR)+p_('M72,30C62,24 50,24 42,31V60C50,54 62,54 72,59Z','#E9DCC4')+p_('M78,22C83,27 83,35 78,40M86,14C95,24 95,38 86,48','none',GO,4)),
 stand=('#A0602C',p_('M20,62H80L70,50H30Z',GO)+p_('M38,8H64L60,52H34Z',DK)+p_('M41,13H59L56,46H38Z','#8CC4E3')),
 lamp=('#B07D12',p_('M50,6A21,21 0 0 1 62,44V50H38V44A21,21 0 0 1 50,6Z',CR)+p_('M40,55H60M43,62H57','none',GO,5)+p_('M44,30L50,36L56,30','none','#B07D12',3)),
 plane=('#2F7FB5',p_('M12,36L88,8L66,62L48,44Z',CR)+p_('M88,8L48,44L46,62L56,51Z','#BFDDED')),
 moon=('#525AA8',p_('M58,8A28,28 0 1 0 74,50A23,23 0 0 1 58,8Z',GO)+c_(76,18,3,W)+c_(86,34,2.2,W)+c_(26,14,2.2,W)),
 morning=('#D0802A',p_('M28,50A22,22 0 0 1 72,50Z',GO)+p_('M50,8V18M22,20L29,27M78,20L71,27M10,44H18M82,44H90','none',CR,4.4)+r_(10,54,80,6,CR,3)),
 evening=('#A8482C',c_(50,34,19,GO)+p_('M14,62C16,42 34,40 50,46C66,52 84,42 86,62Z','#5E1F2C')+p_('M30,18L24,12M70,18L76,12M50,10V4','none',CR,4)),
 waking=('#4C86B8',r_(24,6,52,58,CR,6)+r_(29,11,42,48,'#BFE3F5',2)+c_(50,38,12,GO)+p_('M50,11V59M29,34H71','none',CR,4)),
 heart=('#C2574B',p_('M50,22C60,2 90,14 80,38C73,52 58,60 50,66C42,60 27,52 20,38C10,14 40,2 50,22Z',CR)),
 salawat=('#C2963E',p_('M26,48C26,26 42,22 50,8C58,22 74,26 74,48Z','#2E7D5B')+r_(22,48,56,8,CR,2)+r_(28,56,44,8,'#E9DCC4')+p_('M50,8V1','none',CR,3)),
 gym=('#5A3B6E',r_(34,31,32,8,CR,2)+r_(22,16,11,38,GO,4)+r_(67,16,11,38,GO,4)+r_(12,23,8,24,CR,4)+r_(80,23,8,24,CR,4)),
 gear=('#5C6B7E',o(*[f'<g transform="translate(50,35) rotate({q*45})">{r_(-5,-30,10,14,CR,3)}</g>' for q in range(8)])+c_(50,35,22,CR)+c_(50,35,9,'#5C6B7E')),
 broom=('#6B7F3A',p_('M80,6L54,34','none',GO,5.5)+p_('M44,28L62,44C58,60 40,66 18,64C30,56 34,44 44,28Z',CR)+p_('M36,58L46,46M27,61L40,42','none','#6B7F3A',2.6)),
 term=('#4A5BB0',r_(20,14,48,50,CR,7)+r_(20,14,48,12,GO,6)+r_(27,33,9,9,'#8E9BE0',2)+r_(40,33,9,9,'#8E9BE0',2)+r_(27,47,9,9,'#8E9BE0',2)+p_('M66,34L90,44L66,54L42,44Z',DK)+p_('M54,50V58C60,63 72,63 78,58V50','none',DK,4)),
 letter=('#B24A5E',r_(16,14,68,44,CR,6)+p_('M18,18L50,42L82,18','none','#B24A5E',4.4)+c_(80,15,8,GO)),
 update=('#3C8D5A',c_(50,35,28,CR)+p_('M50,18V46M38,36L50,48L62,36','none','#3C8D5A',6)),
 back=('#7A2F55',r_(30,12,52,52,CR,7)+r_(30,12,52,13,GO,6)+p_('M66,54A12,12 0 1 0 46,42','none','#7A2F55',4.4)+p_('M44,32V43H55','none','#7A2F55',4.4)),
 steps=('#3F8A7A',r_(16,46,20,18,CR,2)+r_(40,32,20,32,CR,2)+r_(64,18,20,46,CR,2)+c_(74,9,6,GO)),
 calendar=('#B05B86',r_(20,10,60,54,CR,7)+r_(20,10,60,14,GO,6)+o(*[r_(27+c*13,31+q*11,8,7,'#D9A6BF' if (c,q)!=(2,1) else '#B05B86',2) for c in range(4) for q in range(3)])),
 timer=('#9A5A28',p_('M32,8H68M32,62H68','none',GO,5.5)+p_('M36,11H64C64,26 54,30 54,35C54,40 64,44 64,59H36C36,44 46,40 46,35C46,30 36,26 36,11Z',CR)+p_('M42,55C44,47 56,47 58,55Z',GO)+p_('M43,20H57C55,26 51,28 50,31C49,28 45,26 43,20Z',GO)),
 times=('#3F7FA5',p_('M28,52A22,22 0 0 1 72,52Z',GO)+p_('M12,52H88M24,62H76','none',CR,5)+p_('M50,10V20M22,22L30,30M78,22L70,30M12,40H20M80,40H88','none',CR,4)),
 lantern=('#5A2F78',p_('M50,3V10','none',GO,3.4)+p_('M38,20C40,12 60,12 62,20Z',GO)+p_('M36,20H64L70,34L62,54H38L30,34Z',CR)+p_('M50,28C56,36 56,46 50,49C44,46 44,36 50,28Z','#D9652F')+r_(35,55,30,8,GO,2)),
)

# how someone feels, as weather and nature
PIC.update(
 wind=('#4E6FA8','<path d="M12,24H58C70,24 70,8 58,9C52,9.500 50,15 54,18" fill="none" stroke="#FFF6E6" stroke-width="4"/><path d="M20,36H78C92,36 91,54 78,53C71,52 71,45 76,44" fill="none" stroke="#FFF6E6" stroke-width="4"/><path d="M12,48H46C56,48 56,62 46,61" fill="none" stroke="#B9CDEE" stroke-width="4"/><path d="M70,18C76,10 86,12 88,14C86,22 78,26 70,18Z" fill="#FFD27A"/>'),
 rain=('#47698A','<g transform="translate(0,-2)"><circle cx="36" cy="28" r="13" fill="#FFF6E6"/><circle cx="54" cy="22" r="17" fill="#FFF6E6"/><circle cx="69" cy="30" r="11" fill="#FFF6E6"/><rect x="25" y="28" width="54" height="13" rx="6.5" fill="#FFF6E6"/></g><path d="M36,48L32,60M50,48L46,64M64,48L60,60" fill="none" stroke="#9FD0EE" stroke-width="4"/>'),
 wave=('#1F7F93','<path d="M0,70V46C14,14 46,2 66,16C78,25 74,38 64,36C68,30 60,24 52,30C44,38 52,52 72,52C84,52 92,48 100,46V70Z" fill="#BDE6EC"/><path d="M0,70V56C16,34 34,26 44,34C40,46 50,60 74,60C86,60 94,57 100,55V70Z" fill="#4FB0C0"/><path d="M74,46H94L90,54H79Z" fill="#8A5A34"/><path d="M83,44V28L93,42Z" fill="#FFF6E6"/>'),
 cracked=('#7B4470','<path d="M50,62C20,44 18,26 27,17C36,9 47,14 50,23C53,14 64,9 73,17C82,26 80,44 50,62Z" fill="#E79AA6"/><path d="M50,23L44,32L54,39L47,48L50,61" fill="none" stroke="#7B4470" stroke-width="3.5"/><path d="M37,34L62,30M39,46L60,43" fill="none" stroke="#FFD27A" stroke-width="4"/>'),
 palm=('#27306B','<circle cx="76" cy="16" r="8" fill="#FFD27A"/><circle cx="24" cy="14" r="1.6" fill="#FFF6E6"/><circle cx="44" cy="9" r="1.6" fill="#FFF6E6"/><circle cx="58" cy="24" r="1.6" fill="#FFF6E6"/><path d="M0,60C26,48 66,48 100,60V70H0Z" fill="#D8B06E"/><path d="M40,56C42,44 40,34 36,26" fill="none" stroke="#8A5A34" stroke-width="4"/><path d="M36,26C28,18 18,22 15,30C24,26 30,26 36,26C30,30 26,36 27,44C31,36 34,31 36,26C42,30 46,36 46,43C49,34 44,28 36,26C46,24 52,27 56,33C56,22 46,17 36,26Z" fill="#5FB27E"/>'),
 flame=('#8E2F22','<path d="M50,66C28,66 24,46 34,34C36,40 40,42 42,40C38,24 48,12 56,5C54,18 74,26 74,46C74,58 64,66 50,66Z" fill="#F28A3C"/><path d="M51,66C39,66 37,54 44,46C46,50 49,50 50,47C50,41 53,37 56,34C56,42 65,46 65,54C65,62 59,66 51,66Z" fill="#FFD27A"/>'),
 wall=('#6F7A3A','<path d="M30,70L44,18H56L70,70Z" fill="#E5D3A4"/><path d="M50,68V60M50,24V20" fill="none" stroke="#B79F62" stroke-width="3"/><rect x="10" y="30" width="18" height="9" rx="2" fill="#B5583F"/><rect x="30" y="30" width="24" height="9" rx="2" fill="#C96B4E"/><rect x="56" y="30" width="20" height="9" rx="2" fill="#B5583F"/><rect x="78" y="30" width="12" height="9" rx="2" fill="#C96B4E"/><rect x="10" y="41" width="10" height="9" rx="2" fill="#C96B4E"/><rect x="22" y="41" width="24" height="9" rx="2" fill="#B5583F"/><rect x="48" y="41" width="24" height="9" rx="2" fill="#C96B4E"/><rect x="74" y="41" width="16" height="9" rx="2" fill="#B5583F"/><rect x="10" y="52" width="20" height="9" rx="2" fill="#B5583F"/><rect x="32" y="52" width="22" height="9" rx="2" fill="#C96B4E"/><rect x="56" y="52" width="24" height="9" rx="2" fill="#B5583F"/><rect x="82" y="52" width="8" height="9" rx="2" fill="#C96B4E"/>'),
 wilted=('#5A4A6E','<path d="M50,66C50,44 48,30 58,20" fill="none" stroke="#8FB08A" stroke-width="4"/><path d="M50,50C42,42 34,46 32,54C40,58 46,56 50,50Z" fill="#8FB08A"/><path d="M56,18C64,10 76,16 76,26C80,30 76,38 71,36C68,41 62,38 63,33C58,32 54,24 56,18Z" fill="#D98BA4"/><path d="M34,62C36,58 41,59 42,63C39,66 35,66 34,62Z" fill="#D98BA4"/><path d="M64,64C67,60 72,62 72,66C68,68 65,67 64,64Z" fill="#D98BA4"/>'),
 storm=('#2B2F57','<g transform="translate(0,-3)"><circle cx="36" cy="28" r="13" fill="#8E95C4"/><circle cx="54" cy="22" r="17" fill="#8E95C4"/><circle cx="69" cy="30" r="11" fill="#8E95C4"/><rect x="25" y="28" width="54" height="13" rx="6.5" fill="#8E95C4"/></g><path d="M54,37L43,53H52L47,68L65,48H55L60,37Z" fill="#FFD27A"/>'),
 bloom=('#C97A2B','<g transform="translate(50,33) rotate(0)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(45)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(90)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(135)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(180)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(225)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(270)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><g transform="translate(50,33) rotate(315)"><ellipse cx="0" cy="-17" rx="8" ry="12" fill="#FFF6E6"/></g><circle cx="50" cy="33" r="10" fill="#FFD27A"/><path d="M50,58V70" fill="none" stroke="#5E8F4E" stroke-width="4"/>'),
)

# pages that had to share a picture with their neighbor
PIC.update(
 web=('#2E6E7A',c_(50,35,28,CR)+f'<ellipse cx="50" cy="35" rx="12" ry="28" fill="none" stroke="#2E6E7A" stroke-width="3.5"/>'+p_('M23,35H77M27,21H73M27,49H73','none','#2E6E7A',3.5)),
 eye=('#3D5AA0',p_('M12,35C28,12 72,12 88,35C72,58 28,58 12,35Z',CR)+c_(50,35,13,'#3D5AA0')+c_(50,35,6,DK)+p_('M24,62L76,8','none',GO,6)),
 shut=('#8C2F4E',ph(35,'#5A1E33')+r_(39,32,22,18,GO,3)+p_('M43,32V27A7,7 0 0 1 57,27V32','none',GO,4)),
 fountain=('#1F6F86',p_('M22,46H78C76,58 66,64 50,64S24,58 22,46Z',CR)+r_(18,40,64,7,GO,3.5)+p_('M50,40V14M50,18C40,8 30,18 30,34M50,18C60,8 70,18 70,34','none','#BFE9FB',4.4)),
)

# rows of settings that had none
PIC.update(
 bell=('#C4822A',p_('M50,8C36,8 30,19 30,32C30,44 26,48 22,52H78C74,48 70,44 70,32C70,19 64,8 50,8Z',CR)+c_(50,60,6,GO)+p_('M16,26C16,18 20,13 24,10M84,26C84,18 80,13 76,10','none',GO,4)),
 battery=('#4F7F4A',r_(18,18,58,34,CR,7)+r_(76,28,8,14,CR,3)+r_(24,24,30,22,'#7DB36F',3)+p_('M58,22L46,37H54L50,49L66,31H57Z',GO)),
 tone=('#6B57B0',p_('M40,50V16L70,9V43','none',CR,6)+e_(32,51,11,9,CR)+e_(62,45,11,9,CR)+p_('M40,26L70,19','none',GO,5)),
)

# what it learned, now that the lamp is the lights’ own
PIC.update(
 chart=('#3F7C8C',r_(24,32,12,18,CR,3)+r_(44,20,12,30,GO,3)+r_(64,10,12,40,CR,3)+r_(18,50,64,4,CR,2)),
)

# your day, and a sticker that's read by touch
PIC.update(
 yourday=('#B4683C',c_(26,18,9,GO)+r_(18,34,64,6,CR,3)+r_(18,45,44,6,CR,3)+r_(42,12,40,6,CR,3)+r_(50,23,32,6,CR,3)),
 nfc=('#2D6F8E',r_(26,8,26,44,CR,6)+r_(31,14,16,28,'#2D6F8E',2)+p_('M60,20C65,26 65,34 60,40M69,14C77,23 77,37 69,46','none',GO,4.5)),
)

# parts of Zawiya in the list of what’s out of the way that had no picture to themselves
PIC.update(
 doorway=('#2F7A6B',p_(ap(26,54,48,48),CR)+p_(ap(36,54,28,34),'#1F5248')+c_(57,40,2.6,GO)),
 sunhigh=('#2E86C8',c_(50,28,13,GO)+p_('M50,4V10M50,46V52M26,28H32M68,28H74M33,11L37,15M63,41L67,45M33,45L37,41M63,15L67,11','none',GO,4)),
 stars=('#2B2F66',p_('M36,9L41,22L54,27L41,32L36,45L31,32L18,27L31,22Z',GO)+p_('M70,28L73,36L81,39L73,42L70,50L67,42L59,39L67,36Z',CR)+c_(72,13,3,W)+c_(16,48,2.4,W)),
 hourglass=('#A8652F',r_(30,6,40,6,CR,3)+r_(30,48,40,6,CR,3)+p_('M35,12H65C65,22 56,26 53,30C56,34 65,38 65,48H35C35,38 44,34 47,30C44,26 35,22 35,12Z',CR)+p_('M42,20H58L50,28Z',GO)+p_('M39,47C41,40 59,40 61,47Z',GO)),
 onestar=('#40357A',p_('M44,10A22,22 0 1 0 60,46A18,18 0 0 1 44,10Z',CR)+p_('M70,10L74,21L85,25L74,29L70,40L66,29L55,25L66,21Z',GO)),
 mats=('#6E3B63',r_(16,10,18,40,CR,3)+r_(41,10,18,40,CR,3)+r_(66,10,18,40,CR,3)+p_(ap(19,44,12,26)+ap(44,44,12,26)+ap(69,44,12,26),GO)),
)

# what a row of an action sheet does
PIC.update(
 edit=('#2F6FA8',p_('M28,60L33,43L66,10L80,24L47,57Z',GO)+p_('M66,10L73,3L87,17L80,24Z','#E79AA6')+p_('M28,60L33,43L47,57Z',CR)+p_('M28,60L30.5,51.5L36.5,57.5Z',DK)),
 plus=('#3C8D5A',c_(50,35,28,CR)+p_('M50,20V50M35,35H65','none','#3C8D5A',7)),
 undo=('#7D4B8E',p_('M34,24H58A15,15 0 0 1 58,54H36','none',CR,7)+p_('M44,10L30,24L44,38','none',GO,7)),
 file=('#4C7A8F',p_('M28,4H60L74,18V66H28Z',CR)+p_('M60,4V18H74Z','#B8CBD6')+p_('M38,30H64M38,41H64M38,52H54','none','#9DB9CC',4)),
 paste=('#A0602C',r_(28,10,44,56,GO,5)+r_(33,17,34,44,CR,2)+r_(40,4,20,12,DK,4)+p_('M39,29H61M39,39H61M39,49H52','none','#C9B79A',3.6)),
 wider=('#6B57B0',c_(50,35,30,'#8C7BC8')+c_(50,35,18,'#B3A6E0')+p_('M50,48C43,39 38,34 38,27A12,12 0 0 1 62,27C62,34 57,39 50,48Z',CR)+c_(50,27,4.6,'#6B57B0')),
)

# ---- the three places, 390 wide. The names go on in the app, so they can be read in any language ----
def S_(n,x,y,w): return f'<g transform="translate({x},{y}) scale({w/100})">{PIC[n][1]}</g>'
bk=lambda x,b,hs,cs,w=17: o(*[r_(x+i*(w+2),b-h,w,h,c,2)+r_(x+i*(w+2)+4,b-h+12,w-8,4,GO) for i,(h,c) in enumerate(zip(hs,cs))])
BC=['#8A2F1D','#2E7D5B','#2C5E93','#B98A3A','#7A4B9A','#B24A5E']
shelf=lambda y: r_(30,y,330,12,'#8A5A34')+r_(30,y+12,330,5,'#3B2413')
lib=p_(ap(8,764,374,672),'#8A5A34')+p_(ap(22,764,346,652),'#3B2413')+p_(ap(30,764,330,640),'#54341D')
lib+=f'<circle cx="195" cy="262" r="112" fill="#FFD98A" opacity=".22"></circle><circle cx="195" cy="262" r="78" fill="#FFD98A" opacity=".25"></circle>'+S_('quran',110,196,170)+shelf(322)
lib+=bk(48,500,[88,100,92,104,86],BC)+shelf(500)+p_('M226,500V430H262V500Z','#2E7D5B')+p_('M262,500V414H298V500Z','#2C5E93')+p_('M298,500V424H334V500Z','#B24A5E')+p_('M280,440C288,430 296,440 292,450C288,458 281,462 280,462C279,462 272,458 268,450C264,440 272,430 280,440Z',GO)
lib+=bk(46,676,[112,118,106,120,110,116,104],BC+BC,19)+shelf(676)+f'<g transform="translate(214,566) scale(1.45)">{r_(8,14,56,62,"#B24A5E",4)+r_(14,14,6,62,GO)+p_("M28,34H56M28,46H56M28,58H48","none",CR,3.4)+p_("M66,76L62,60L82,28L92,34L72,66Z",GO)}</g>'
# the fruit of the tree: where each hangs, its picture and its own color
FRUIT=[('masjid',118,132,'#2B8C86'),('dhikr',272,132,'#7D4B8E'),('morning',62,244,'#D0802A'),('evening',195,222,'#A8482C'),('sleep',328,244,'#3A3F86'),('waking',62,362,'#4C86B8'),('pin',195,340,'#6B57B0'),('meal',328,362,'#D9652F'),('salawat',128,456,'#C2963E'),('duas',262,456,'#2F7A6B')]
tre=''.join(c_(x,y,r,c) for x,y,r,c in [(195,300,176,'#3F7A55'),(66,340,116,'#3F7A55'),(324,340,116,'#3F7A55'),(110,220,110,'#4F8F6B'),(280,220,110,'#4F8F6B'),(195,190,120,'#5B9E76'),(195,420,140,'#4F8F6B')])
tre=f'<rect x="0" y="0" width="390" height="764" fill="#CFE8D4"/>'+p_('M160,764C176,690 176,600 170,480H220C214,600 214,690 236,764Z','#6B4630')+p_('M172,560C130,540 110,510 96,470M216,560C262,540 280,510 296,470','none','#6B4630',16)+tre+p_('M0,690C110,660 280,670 390,694V764H0Z','#7DB36F')
for n,x,y,c in FRUIT: tre+=p_(f'M{x},{y-50}V{y-36}','none','#2F5B3E',4)+c_(x,y,38,CR)+c_(x,y,34,c)+S_(n,x-25,y-17.5,50)
tre+=c_(118,636,46,CR)+c_(118,636,41,'#C2574B')+S_('heart',90,617,56)
fo=r_(0,0,390,470,'#1F6F86')+''.join(p_(f'M{x},{y}l14,14l-14,14l-14,-14Z','#247C94') for x in range(0,400,39) for y in range(80,470,39))
for x,w,h,c in [(14,112,250,'#17607F'),(139,112,290,'#5A2F78'),(264,112,250,'#24694B')]: fo+=p_(ap(x-7,430,w+14,h+12),'#FFF1D2')+p_(ap(x,430,w,h),c)
fo+=r_(0,430,390,334,'#E9D3A6')+r_(0,430,390,9,'#C9AC72')+f'<ellipse cx="195" cy="676" rx="182" ry="58" fill="#C9AC72"/><ellipse cx="195" cy="660" rx="182" ry="58" fill="#FFF1D2"/><ellipse cx="195" cy="656" rx="160" ry="46" fill="#3FA9C9"/><ellipse cx="195" cy="652" rx="110" ry="28" fill="#6CC6E0"/>'+r_(186,560,18,96,'#FFF1D2',4)+f'<ellipse cx="195" cy="562" rx="52" ry="13" fill="#FFF1D2"/><ellipse cx="195" cy="559" rx="42" ry="8" fill="#6CC6E0"/>'+p_('M195,556V520M195,522C190,500 160,506 152,552M195,522C200,500 230,506 238,552M150,562C130,570 118,600 116,640M240,562C260,570 272,600 274,640','none','#BFE9FB',5)
PLACES=dict(library=("<rect x='0' y='0' width='390' height='764' fill='#2B1A0F'/>"+lib,'#2B1A0F'),tree=(tre,'#2F6B45'),fountain=(fo,'#1F6F86'))

# ---- to Android's own format ----
def argb(c,a=1): return '#%02X%s'%(round(float(a)*255),c[1:].upper())
def f(v): return f'{float(v):.2f}'.rstrip('0').rstrip('.')
def shape(d,e,a):
    s=f'<path android:pathData="{d}"'
    if e.get('fill','none')!='none': s+=f' android:fillColor="{argb(e.get("fill"),e.get("opacity",1))}"'
    if e.get('stroke','none')!='none': s+=f' android:strokeColor="{argb(e.get("stroke"))}" android:strokeWidth="{e.get("stroke-width")}" android:strokeLineCap="round" android:strokeLineJoin="round"'
    return a+s+'/>'
def walk(e,a='    '):
    g=lambda k: float(e.get(k,0)); out=[]
    if e.tag=='rect':
        x,y,w,h=g('x'),g('y'),g('width'),g('height'); r=min(g('rx'),w/2,h/2)
        d=f'M{f(x)},{f(y)}h{f(w)}v{f(h)}h{f(-w)}z' if not r else f'M{f(x+r)},{f(y)}h{f(w-2*r)}a{f(r)},{f(r)} 0 0 1 {f(r)},{f(r)}v{f(h-2*r)}a{f(r)},{f(r)} 0 0 1 {f(-r)},{f(r)}h{f(2*r-w)}a{f(r)},{f(r)} 0 0 1 {f(-r)},{f(-r)}v{f(2*r-h)}a{f(r)},{f(r)} 0 0 1 {f(r)},{f(-r)}z'
        out.append(shape(d,e,a))
    elif e.tag in('circle','ellipse'):
        A=g('r') or g('rx'); B=g('r') or g('ry'); out.append(shape(f'M{f(g("cx")-A)},{f(g("cy"))}a{f(A)},{f(B)} 0 1 0 {f(2*A)},0a{f(A)},{f(B)} 0 1 0 {f(-2*A)},0z',e,a))
    elif e.tag=='path': out.append(shape(e.get('d'),e,a))
    elif e.tag=='g':
        t=e.get('transform',''); s=''
        for k,v in re.findall(r'(\w+)\(([^)]*)\)',t):
            v=[float(q) for q in v.split(',')]
            s+={'translate':lambda: f' android:translateX="{f(v[0])}" android:translateY="{f(v[1])}"','scale':lambda: f' android:scaleX="{f(v[0])}" android:scaleY="{f(v[-1])}"','rotate':lambda: f' android:rotation="{f(v[0])}"'}[k]()
        out.append(f'{a}<group{s}>'); [out.extend(walk(q,a+'    ')) for q in e]; out.append(a+'</group>')
    else: raise SystemExit('no way to draw '+e.tag)
    return out
def vector(name,svg,w,h):
    x='\n'.join(q for e in ET.fromstring(f'<g>{svg}</g>') for q in walk(e))
    # an arrow back points the other way where the reading does
    turns=' android:autoMirrored="true"' if name=='pic_undo' else ''
    s=f'<!-- Made by tools/pics.py -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{w}dp" android:height="{h}dp" android:viewportWidth="{w}" android:viewportHeight="{h}"{turns}>\n{x}\n</vector>\n'
    open(os.path.join(RES,name+'.xml'),'w',encoding='utf8',newline='\n').write(s)

# ---- the five skies on the home screen widget, 58 by 92. The one that's on is taller and edged in gold ----
# sky at the top and bottom, the ground, the sun or moon and how far down it stands. core/Hours.kt has the same colors
SKIES=dict(fajr=('#33477F','#E8B3A8','#7D8CC4','#FFD98A',.66),dhuhr=('#6DB9E3','#E4F4FB','#F1D7A8','#FFC94D',.24),asr=('#F3B94E','#FDEBC6','#E2A24C','#FFF6DF',.40),
 maghrib=('#C9472F','#FFC27A','#C7604A','#FFE3A3',.62),isha=('#0C1130','#363C7C','#444C8C','#FFF3CE',.30))
def arch(x,t,w,b,up,low): return f'M{x},{t+up}A{up},{up} 0 0 1 {x+up},{t}H{x+w-up}A{up},{up} 0 0 1 {x+w},{t+up}V{b-low}Q{x+w},{b} {x+w-low},{b}H{x+low}Q{x},{b} {x},{b-low}Z'
def sky(name,on):
    top,bottom,land,orb,at=SKIES[name]; x,t,w,b=(3,3,52,89) if on else (0,14,58,92); h=b-t; up=w//2; low=8 if on else 10
    def disc(cx,cy,r,c,a=1): return shape(f'M{f(cx-r)},{f(cy)}a{f(r)},{f(r)} 0 1 0 {f(2*r)},0a{f(r)},{f(r)} 0 1 0 {f(-2*r)},0z',{'fill':c,'opacity':a},'    ')
    out=[f'    <path android:pathData="{arch(x,t,w,b,up,low)}">\n        <aapt:attr name="android:fillColor">\n            <gradient android:type="linear" android:startX="0" android:startY="{t}" android:endX="0" android:endY="{b}" android:startColor="{argb(top)}" android:endColor="{argb(bottom)}" />\n        </aapt:attr>\n    </path>']
    cx=x+w*.58; cy=t+h*at
    if name=='isha':
        out+=[disc(cx,cy,9,orb),disc(cx+4.5,cy-2.5,7.8,'#161C45')]
        out+=[disc(x+w*a,t+h*q,1,'#FFFFFF') for a,q in ((.2,.22),(.34,.46),(.78,.5),(.84,.24),(.5,.1))]
    else: out+=[disc(cx,cy,14,'#FFFFFF',.28),disc(cx,cy,8.5,orb)]
    g=t+h*.78
    out.append(shape(f'M{x},{f(g)}C{f(x+w*.3)},{f(g-6)} {f(x+w*.6)},{f(g+4)} {x+w},{f(g-3)}V{b-low}Q{x+w},{b} {x+w-low},{b}H{x+low}Q{x},{b} {x},{b-low}Z',{'fill':land},'    '))
    if on: out.append(shape(arch(1.5,1.5,55,90.5,27.5,10),{'stroke':'#FFD98A','stroke-width':'3'},'    '))
    n='widget_sky_'+name+('_on' if on else '')
    q=f'<!-- Made by tools/pics.py -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="58dp" android:height="92dp" android:viewportWidth="58" android:viewportHeight="92">\n'+'\n'.join(out)+'\n</vector>\n'
    open(os.path.join(RES,n+'.xml'),'w',encoding='utf8',newline='\n').write(q)

for n,(c,s) in PIC.items(): vector('pic_'+n,s,100,70)
for n in SKIES: sky(n,False); sky(n,True)
for n,(s,c) in PLACES.items(): vector('place_'+n,s,390,764)
k='package com.samisalah.zawiya.ui\n\nimport com.samisalah.zawiya.R\n\n/** Every picture in the app and the color it stands on. Made by tools/pics.py, so change them there. */\nenum class Pic(val id: String, val res: Int, val color: Int) {\n'
k+=',\n'.join(f'    {n.upper()}("{n}", R.drawable.pic_{n}, {argb(c).replace("#","0x")}.toInt())' for n,(c,s) in PIC.items())+';\n\n    companion object {\n        /** The words for a kind of task that isn’t also the name of its picture. */\n        private val also = mapOf("study" to "klass", "errand" to "bag", "family" to "people", "travel" to "plane", "clean" to "broom")\n\n        fun of(id: String): Pic? = (also[id] ?: id).let { n -> entries.firstOrNull { it.id == n } }\n    }\n}\n'
open(os.path.join(ROOT,'app/src/main/kotlin/com/samisalah/zawiya/ui/Pic.kt'),'w',encoding='utf8',newline='\n').write(k)
print(len(PIC),'pictures,',len(PLACES),'places')
if '--look' in sys.argv:
    os.makedirs(os.path.join(ROOT,'build'),exist_ok=True); s=''
    for i,(n,(c,q)) in enumerate(PIC.items()):
        x=i%10*150; y=i//10*150; s+=f'<g transform="translate({x+10},{y+10})"><rect width="130" height="104" rx="20" fill="{c}"/><g transform="translate(15,17)">{q}</g><text x="65" y="126" font-size="16" text-anchor="middle" font-family="Segoe UI">{n}</text></g>'
    y0=(len(PIC)+9)//10*150
    for i,(n,(q,c)) in enumerate(PLACES.items()): s+=f'<g transform="translate({i*410+10},{y0+10})">{q}</g>'
    open(os.path.join(ROOT,'build/pics.svg'),'w',encoding='utf8').write(f'<svg xmlns="http://www.w3.org/2000/svg" width="1500" height="{y0+790}" stroke-linecap="round" stroke-linejoin="round">{s}</svg>')
