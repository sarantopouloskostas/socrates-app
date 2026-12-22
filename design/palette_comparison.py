"""Render two comparable Socrates dashboard studies using the same geometry."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageColor
import math

OUT = Path(__file__).resolve().parent
S = 2
W, H = 560, 820
FONTS = Path("C:/Windows/Fonts")
REG = FONTS / "segoeui.ttf"
BOLD = FONTS / "segoeuib.ttf"
SERIF = FONTS / "georgia.ttf"

PALETTES = [
    dict(file="socrates-forest-amber.png", title="Δασικό πράσινο",
         subtitle="Κρεμ · Κεχριμπαρί", base="#214C43", cream="#F7F4ED",
         accent="#FFB547", ink="#202D2A", muted="#596A63", line="#DCDDD1"),
    dict(file="socrates-navy-blue.png", title="Σκούρο μπλε",
         subtitle="Κρεμ · Ηλεκτρικό μπλε", base="#15243B", cream="#F7F4ED",
         accent="#397BFF", ink="#202D2A", muted="#536174", line="#D8DFE7"),
]

def rgb(c):
    return ImageColor.getrgb(c) if isinstance(c, str) else c

def blend(a, b, amount):
    a, b = rgb(a), rgb(b)
    return tuple(round(x * (1 - amount) + y * amount) for x, y in zip(a, b))

def pt(p):
    return tuple(round(v * S) for v in p)

def rect(box):
    return tuple(round(v * S) for v in box)

def font(size, face=REG):
    return ImageFont.truetype(str(face), round(size * S))

def rounded(d, box, radius, fill, outline=None, width=1):
    d.rounded_rectangle(rect(box), round(radius*S), fill=rgb(fill),
                        outline=rgb(outline) if outline else None, width=round(width*S))

def line(d, points, color, width=1):
    d.line([pt(p) for p in points], fill=rgb(color), width=round(width*S), joint="curve")

def circle(d, box, fill=None, outline=None, width=1):
    d.ellipse(rect(box), fill=rgb(fill) if fill else None,
              outline=rgb(outline) if outline else None, width=round(width*S))

def text(d, xy, value, size, color, face=REG, anchor="lt"):
    d.text(pt(xy), value, font=font(size, face), fill=rgb(color), anchor=anchor)

def cubic(a, b, c, e, n=24):
    return [((1-t)**3*a[0]+3*(1-t)**2*t*b[0]+3*(1-t)*t*t*c[0]+t**3*e[0],
             (1-t)**3*a[1]+3*(1-t)**2*t*b[1]+3*(1-t)*t*t*c[1]+t**3*e[1])
            for t in (i/n for i in range(n+1))]

def portrait(d, x, y, w, h, base):
    def p(a): return (x + a[0]*w/120, y + a[1]*h/140)
    def poly(points, color): d.polygon([pt(p(a)) for a in points], fill=rgb(color))
    def oval(box, color, outline=None, width=1):
        x1,y1=p((box[0],box[1])); x2,y2=p((box[2],box[3]))
        circle(d,(x1,y1,x2,y2),color,outline,width)
    def stroke(points, color, width):
        line(d,[p(a) for a in points],color,width*w/120)
    hair="#E8E1CC"; shadow="#B8B8A0"; skin="#C78959"; dark="#243E37"
    poly(cubic((4,140),(9,112),(32,106),(60,105))+
         cubic((60,105),(91,105),(111,117),(118,140)), base)
    poly([(36,110),(59,137),(77,108),(67,140),(46,140)],"#86A294")
    oval((22,11,99,105),shadow)
    for cx,cy,r in [(30,34,12),(38,23,13),(52,16,13),(68,16,14),
                    (83,22,13),(92,35,11),(25,53,10),(95,54,9)]:
        oval((cx-r,cy-r,cx+r,cy+r),hair)
    oval((29,27,92,105),skin)
    oval((24,56,36,73),skin); oval((87,56,98,73),skin)
    beard=(cubic((30,68),(34,78),(39,77),(44,78))+
           cubic((44,78),(51,72),(64,72),(72,78))+
           cubic((72,78),(79,79),(85,74),(90,67))+
           cubic((90,67),(92,95),(75,115),(60,123))+
           cubic((60,123),(43,114),(30,94),(30,68)))
    poly(beard,hair)
    stroke(cubic((43,88),(52,82),(69,82),(78,88)),shadow,3)
    stroke([(37,48),(50,46)],dark,3); stroke([(69,46),(82,48)],dark,3)
    oval((42.6,54.6,47.4,59.4),dark); oval((73.6,54.6,78.4,59.4),dark)
    for cx in (44,77):
        a,b=p((cx-12,45)); c,e=p((cx+12,69))
        circle(d,(a,b,c,e),None,dark,2.4*w/120)
    stroke([(56,55),(65,55)],dark,2)
    stroke([(60,58),(57,70)],"#9C6041",2)

def icon(d, kind, cx, cy, color):
    if kind == "home":
        line(d,[(cx-7,cy),(cx,cy-7),(cx+7,cy)],color,1.6)
        line(d,[(cx-5,cy-1),(cx-5,cy+6),(cx-1,cy+6),(cx-1,cy+2),
                (cx+2,cy+2),(cx+2,cy+6),(cx+5,cy+6),(cx+5,cy-1)],color,1.6)
    elif kind == "focus":
        circle(d,(cx-7,cy-7,cx+7,cy+7),None,color,1.6)
        circle(d,(cx-3,cy-3,cx+3,cy+3),None,color,1.6)
    elif kind == "bars":
        for dx,height in [(-6,6),(-1,11),(4,15)]:
            rounded(d,(cx+dx,cy+6-height,cx+dx+3,cy+6),1,color)
    else:
        circle(d,(cx-6,cy-6,cx+6,cy+6),None,color,1.6)
        circle(d,(cx-2,cy-2,cx+2,cy+2),None,color,1.4)
        for angle in range(0,360,45):
            a=math.radians(angle)
            line(d,[(cx+6*math.cos(a),cy+6*math.sin(a)),
                    (cx+8*math.cos(a),cy+8*math.sin(a))],color,1.5)

def render(pal):
    base,cream,accent,ink,muted,edge=(pal[k] for k in ("base","cream","accent","ink","muted","line"))
    paper="#FFFDF8"; quiet=blend(cream,base,.12); track=blend(base,"#FFFFFF",.22)
    bg="#E8E7E0"
    im=Image.new("RGBA",(W*S,H*S),rgb(bg)+(255,))
    d=ImageDraw.Draw(im)
    circle(d,(49,146,511,608),blend(bg,cream,.32))
    circle(d,(69,166,491,586),blend(bg,cream,.24))
    text(d,(100,15),"SOCRATES  /  COLOR STUDY",8,muted,BOLD)
    text(d,(100,31),pal["title"],27,base,SERIF)
    text(d,(101,67),pal["subtitle"],12,muted)
    shadow=Image.new("RGBA",im.size)
    sd=ImageDraw.Draw(shadow)
    rounded(sd,(100,108,460,742),32,(20,25,26,90))
    shadow=shadow.filter(ImageFilter.GaussianBlur(12*S))
    im=Image.alpha_composite(im,shadow); d=ImageDraw.Draw(im)
    rounded(d,(98,99,462,735),32,"#202624")
    rounded(d,(103,104,457,730),28,cream)
    text(d,(121,114),"9:41",10,ink,BOLD)
    rounded(d,(259,110,301,120),5,"#202624")
    for i,ht in enumerate((3,5,7,9)):
        rounded(d,(411+i*3,121-ht,413+i*3,121),1,ink)
    rounded(d,(428,113,443,121),2,cream,ink,1)
    rounded(d,(430,115,440,119),1,ink)
    rounded(d,(444,115,446,119),1,ink)
    circle(d,(121,140,148,167),base)
    text(d,(134.5,153.5),"Σ",19,accent,SERIF,"mm")
    text(d,(156,140),"SOCRATES",13,base,BOLD)
    text(d,(156,156),"Χώρος συγκέντρωσης",8.5,muted)
    text(d,(121,182),"ΣΑΒΒΑΤΟ, 19 ΔΕΚΕΜΒΡΙΟΥ",8,muted,BOLD)
    text(d,(120,196),"Η εστίασή σου",25,ink,SERIF)
    rounded(d,(120,231,440,403),20,base)
    text(d,(135,244),"ΗΜΕΡΗΣΙΟΣ ΣΤΟΧΟΣ",8.5,accent,BOLD)
    ring=(140,265,215,340)
    circle(d,ring,None,track,6)
    d.arc(rect(ring),-90,126,fill=rgb(accent),width=round(6*S))
    for angle in (-90,126):
        a=math.radians(angle); cx=177.5+37.5*math.cos(a); cy=302.5+37.5*math.sin(a)
        circle(d,(cx-3,cy-3,cx+3,cy+3),accent)
    text(d,(177.5,298),"36′",24,paper,SERIF,"mm")
    text(d,(177.5,316),"εστίαση",8,paper,REG,"mm")
    text(d,(231,273),"Στόχος 60′",16,paper,BOLD)
    text(d,(231,298),"3 ημέρες σερί",11,accent,BOLD)
    text(d,(231,317),"Χρόνος εστίασης",9,paper)
    rounded(d,(135,354,425,390),12,accent)
    button_ink=base if pal["file"].startswith("socrates-forest") else "#101A2D"
    text(d,(280,372),"Έναρξη session  →",12,button_ink,BOLD,"mm")
    text(d,(121,416),"ΠΡΟΤΑΣΗ ΓΙΑ ΣΕΝΑ",8.5,muted,BOLD)
    rounded(d,(120,433,440,553),18,base)
    text(d,(133,443),"Ο ΣΩΚΡΑΤΗΣ ΛΕΕΙ",8,accent,BOLD)
    rounded(d,(132,460,314,540),12,paper)
    text(d,(143,470),"Πάρε τρεις αργές",11.5,ink)
    text(d,(143,486),"ανάσες πριν από το",11.5,ink)
    text(d,(143,502),"επόμενο βήμα.",11.5,ink)
    portrait(d,324,446,99,104,blend(base,"#10231D",.35))
    rounded(d,(120,566,440,654),17,paper,edge)
    text(d,(133,575),"Η εβδομάδα σου",14,ink,BOLD)
    text(d,(397,577),"Recap →",9,base,BOLD)
    for i,day in enumerate(("Δ","Τ","Τ","Π","Π","Σ","Κ")):
        cx=144+i*45
        text(d,(cx,602),day,8,muted,BOLD,"mm")
        filled=i in (3,4,5)
        circle(d,(cx-10,612,cx+10,632),base if filled else quiet)
        if filled:
            line(d,[(cx-4,622),(cx-1,625),(cx+5,618)],paper,1.5)
        else:
            text(d,(cx,622),str(14+i),8,muted,BOLD,"mm")
    rounded(d,(103,666,457,730),28,paper)
    rounded(d,(103,666,457,703),0,paper)
    line(d,[(103,666),(457,666)],edge)
    for i,(kind,label) in enumerate((("home","Σήμερα"),("focus","Εστίαση"),("bars","Ανασκόπηση"),("settings","Ρυθμίσεις"))):
        cx=147+i*89
        if i==0: rounded(d,(cx-38,672,cx+38,710),10,quiet)
        color=base if i==0 else muted
        icon(d,kind,cx,684,color)
        text(d,(cx,701),label,8.5,color,BOLD if i==0 else REG,"mm")
    rounded(d,(256,721,304,724),2,"#202624")
    for x,label,col in [(100,"Βάση",base),(218,"Φόντο",cream),(336,"Accent",accent)]:
        rounded(d,(x,757,x+22,779),6,col,blend(col,ink,.12))
        text(d,(x+29,758),label,9,ink,BOLD)
        text(d,(x+29,773),col,8.5,muted)
    im.convert("RGB").save(OUT/pal["file"],quality=95)

if __name__ == "__main__":
    for palette in PALETTES:
        render(palette)
        print(OUT/palette["file"])
