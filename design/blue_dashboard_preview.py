"""Illustrative rendering of the current blue Socrates dashboard."""
from PIL import Image, ImageDraw, ImageFilter
from palette_comparison import S, W, H, OUT, REG, BOLD, SERIF, rgb, blend, pt, rect, rounded, line, circle, text, portrait, icon

navy="#15243B"; deep="#1F3659"; blue="#2563EB"; ring_blue="#3B82F6"; light="#93B5FF"
amber="#F6BE55"; streak_bg="#263B59"
cream="#F7F4ED"; paper="#FFFDF8"; ink="#1D2736"; muted="#526174"
pale="#E9EEF6"; coach_bg="#EDF2FA"; coach_border="#D5E0F0"; edge="#DCE2EA"; slate="#384E70"
im=Image.new("RGBA",(W*S,H*S),rgb("#E8E7E0")+(255,))
d=ImageDraw.Draw(im)
circle(d,(49,146,511,608),blend("#E8E7E0",cream,.32))
text(d,(100,15),"SOCRATES  /  DESIGN PREVIEW",8,muted,BOLD)
text(d,(100,31),"Μπλε ταυτότητα",27,navy,SERIF)
text(d,(101,67),"Οθόνη Σήμερα · Ενδεικτικά δεδομένα",12,muted)
shadow=Image.new("RGBA",im.size)
rounded(ImageDraw.Draw(shadow),(100,108,460,742),32,(20,25,26,90))
im=Image.alpha_composite(im,shadow.filter(ImageFilter.GaussianBlur(12*S)))
d=ImageDraw.Draw(im)
rounded(d,(98,99,462,735),32,"#202624")
rounded(d,(103,104,457,730),28,cream)
text(d,(121,114),"9:41",10,ink,BOLD)
rounded(d,(259,110,301,120),5,"#202624")
for i,ht in enumerate((3,5,7,9)):
    rounded(d,(411+i*3,121-ht,413+i*3,121),1,ink)
rounded(d,(428,113,443,121),2,cream,ink,1)
rounded(d,(430,115,440,119),1,ink)
rounded(d,(444,115,446,119),1,ink)
circle(d,(121,140,148,167),navy)
text(d,(134.5,153.5),"Σ",19,amber,SERIF,"mm")
text(d,(156,140),"SOCRATES",13,navy,BOLD)
text(d,(156,156),"Χώρος συγκέντρωσης",8.5,muted)
text(d,(121,182),"ΣΑΒΒΑΤΟ, 19 ΔΕΚΕΜΒΡΙΟΥ",8,muted,BOLD)
text(d,(120,196),"Σήμερα",25,ink,SERIF)

mask=Image.new("L",im.size)
rounded(ImageDraw.Draw(mask),(120,231,440,403),20,255)
gradient=Image.new("RGB",im.size, rgb(navy))
gd=ImageDraw.Draw(gradient)
for y in range(231*S,403*S):
    gd.line([(120*S,y),(440*S,y)],fill=blend(deep,navy,(y-231*S)/(172*S)))
im.paste(gradient,(0,0),mask)
d=ImageDraw.Draw(im)
text(d,(135,244),"ΗΜΕΡΗΣΙΟΣ ΣΤΟΧΟΣ",8.5,light,BOLD)
ring=(140,265,215,340)
circle(d,ring,None,slate,6)
d.arc(rect(ring),-90,126,fill=rgb(ring_blue),width=round(6*S))
text(d,(177.5,298),"36′",24,paper,SERIF,"mm")
text(d,(177.5,316),"εστίαση",8,"#CBD5E1",REG,"mm")
text(d,(231,273),"Στόχος 60′",16,paper,BOLD)
rounded(d,(231,296,336,316),10,streak_bg)
circle(d,(239,302,247,310),amber)
text(d,(252,299.5),"3 ημέρες σερί",9.5,amber,BOLD)
text(d,(231,322),"Χρόνος εστίασης",9,"#CBD5E1")
rounded(d,(135,354,425,390),12,blue)
text(d,(280,372),"Έναρξη session  →",12,paper,BOLD,"mm")

rounded(d,(120,421,440,534),18,coach_bg,coach_border,1)
circle(d,(132,443,201,512),deep)
portrait(d,137,449,59,63,deep)
text(d,(214,446),"Ο Σωκράτης προτείνει",11,navy,BOLD)
text(d,(214,465),"Πάρε τρεις αργές ανάσες",10,ink)
text(d,(214,480),"πριν από το επόμενο βήμα.",10,ink)
rounded(d,(120,551,440,642),17,paper,edge)
text(d,(133,561),"Η εβδομάδα σου",14,ink,BOLD)
text(d,(397,563),"Recap →",9,navy,BOLD)
for i,day in enumerate(("Δ","Τ","Τ","Π","Π","Σ","Κ")):
    cx=144+i*45
    text(d,(cx,590),day,8,muted,BOLD,"mm")
    filled=i in (3,4,5)
    circle(d,(cx-10,600,cx+10,620),navy if filled else pale)
    if filled:
        line(d,[(cx-4,610),(cx-1,613),(cx+5,606)],amber,1.7)
    else:
        text(d,(cx,610),str(14+i),8,muted,BOLD,"mm")
text(d,(133,627),"Ημερήσια πρόοδος εστίασης",8,muted)
rounded(d,(103,666,457,730),28,paper)
rounded(d,(103,666,457,703),0,paper)
line(d,[(103,666),(457,666)],edge)
for i,(kind,label) in enumerate((("home","Σήμερα"),("focus","Εστίαση"),("bars","Ανασκόπηση"),("settings","Ρυθμίσεις"))):
    cx=147+i*89
    if i==0: rounded(d,(cx-38,672,cx+38,710),10,pale)
    color=navy if i==0 else muted
    icon(d,kind,cx,684,color)
    text(d,(cx,701),label,8.5,color,BOLD if i==0 else REG,"mm")
rounded(d,(256,721,304,724),2,"#202624")
im.convert("RGB").save(OUT/"socrates-blue-dashboard.png",quality=95)
