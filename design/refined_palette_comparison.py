"""Side-by-side comparison: Current Blue vs Refined Blue + Warm Amber vs Dark Mode."""
from PIL import Image, ImageDraw, ImageFilter
from palette_comparison import (
    S, OUT, REG, BOLD, SERIF, rgb, blend, rect, rounded, line, circle, text, portrait, icon
)

W_TOTAL, H_TOTAL = 1260, 830

VARIANTS = [
    dict(
        tag="ΤΩΡΙΝΗ ΕΚΔΟΣΗ",
        title="Μπλε μονοχρωμία",
        note="Σκούρα γράμματα στο κουμπί · Ψυχροί τόνοι",
        phone_bg="#F7F4ED",
        paper="#FFFDF8",
        ink="#202B3C",
        muted="#526174",
        edge="#D8DFE7",
        navy="#15243B",
        deep="#243E69",
        ring_track="#536782",
        ring_fill="#397BFF",
        card_label="#93B5FF",
        streak_color="#93B5FF",
        streak_bg=None,
        btn_bg="#397BFF",
        btn_fg="#0B1426",
        coach_bg="#E4EBF7",
        coach_border=None,
        coach_title="#15243B",
        day_done_bg="#15243B",
        day_done_fg="#FFFDF8",
        day_idle_bg="#E4EBF7",
        nav_bg="#FFFDF8",
        nav_pill="#E4EBF7",
        nav_active="#15243B",
        swatches=[("Κουμπί", "#397BFF"), ("Κείμενο CTA", "#0B1426"), ("Σερί", "#93B5FF")],
    ),
    dict(
        tag="ΠΡΟΤΑΣΗ ΒΕΛΤΙΩΣΗΣ",
        title="Καθαρό Μπλε + Κεχριμπάρι",
        note="Λευκό CTA υψηλής αντίθεσης · Ζεστό σερί",
        phone_bg="#F7F4ED",
        paper="#FFFDF8",
        ink="#1D2736",
        muted="#526174",
        edge="#DCE2EA",
        navy="#15243B",
        deep="#1F3659",
        ring_track="#384E70",
        ring_fill="#3B82F6",
        card_label="#93B5FF",
        streak_color="#F6BE55",
        streak_bg="#263B59",
        btn_bg="#2563EB",
        btn_fg="#FFFDF8",
        coach_bg="#EDF2FA",
        coach_border="#D5E0F0",
        coach_title="#15243B",
        day_done_bg="#15243B",
        day_done_fg="#F6BE55",
        day_idle_bg="#E9EEF6",
        nav_bg="#FFFDF8",
        nav_pill="#E6EEF9",
        nav_active="#15243B",
        swatches=[("Κουμπί", "#2563EB"), ("Κείμενο CTA", "#FFFDF8"), ("Σερί", "#F6BE55")],
    ),
    dict(
        tag="ΒΡΑΔΙΝΗ ΕΣΤΙΑΣΗ",
        title="Dark Mode (ίδια παλέτα)",
        note="Ξεκούραστο το βράδυ · Ίδια ταυτότητα",
        phone_bg="#0D1626",
        paper="#152338",
        ink="#F2EFE9",
        muted="#94A3B8",
        edge="#243650",
        navy="#182B49",
        deep="#213B63",
        ring_track="#31496B",
        ring_fill="#4F8CFF",
        card_label="#93B5FF",
        streak_color="#F6BE55",
        streak_bg="#273E61",
        btn_bg="#3B82F6",
        btn_fg="#FFFDF8",
        coach_bg="#152338",
        coach_border="#253957",
        coach_title="#93B5FF",
        day_done_bg="#2563EB",
        day_done_fg="#FFFDF8",
        day_idle_bg="#1E304B",
        nav_bg="#121E31",
        nav_pill="#1E3250",
        nav_active="#F2EFE9",
        swatches=[("Φόντο", "#0D1626"), ("Κουμπί", "#3B82F6"), ("Σερί", "#F6BE55")],
    ),
]


def draw_phone(im, ox, v):
    d = ImageDraw.Draw(im)
    text(d, (ox + 18, 22), v["tag"], 8, "#526174", BOLD)
    text(d, (ox + 18, 38), v["title"], 20, "#15243B", SERIF)
    text(d, (ox + 18, 66), v["note"], 10.5, "#526174")

    shadow = Image.new("RGBA", im.size)
    rounded(ImageDraw.Draw(shadow), (ox + 16, 104, ox + 376, 738), 32, (20, 25, 32, 75))
    im_comp = Image.alpha_composite(im, shadow.filter(ImageFilter.GaussianBlur(10 * S)))
    im.paste(im_comp)
    d = ImageDraw.Draw(im)

    rounded(d, (ox + 14, 95, ox + 378, 731), 32, "#1E2328")
    rounded(d, (ox + 19, 100, ox + 373, 726), 28, v["phone_bg"])

    # Status bar
    text(d, (ox + 37, 110), "9:41", 10, v["ink"], BOLD)
    rounded(d, (ox + 175, 106, ox + 217, 116), 5, "#1E2328")
    for i, ht in enumerate((3, 5, 7, 9)):
        rounded(d, (ox + 327 + i * 3, 117 - ht, ox + 329 + i * 3, 117), 1, v["ink"])
    rounded(d, (ox + 344, 109, ox + 359, 117), 2, v["phone_bg"], v["ink"], 1)
    rounded(d, (ox + 346, 111, ox + 356, 115), 1, v["ink"])

    # Brand header
    circle(d, (ox + 37, 136, ox + 64, 163), v["navy"])
    sigma_col = "#F6BE55" if v["streak_bg"] else v["ring_fill"]
    text(d, (ox + 50.5, 149.5), "Σ", 18, sigma_col, SERIF, "mm")
    text(d, (ox + 72, 136), "SOCRATES", 13, v["ink"], BOLD)
    text(d, (ox + 72, 152), "Χώρος συγκέντρωσης", 8.5, v["muted"])
    text(d, (ox + 37, 178), "ΣΑΒΒΑΤΟ, 19 ΔΕΚΕΜΒΡΙΟΥ", 8, v["muted"], BOLD)
    text(d, (ox + 36, 192), "Σήμερα", 24, v["ink"], SERIF)

    # Goal gradient card
    mask = Image.new("L", im.size)
    rounded(ImageDraw.Draw(mask), (ox + 36, 227, ox + 356, 399), 20, 255)
    gradient = Image.new("RGB", im.size, rgb(v["navy"]))
    gd = ImageDraw.Draw(gradient)
    for y in range(227 * S, 399 * S):
        gd.line([(ox * S + 36 * S, y), (ox * S + 356 * S, y)],
                fill=blend(v["deep"], v["navy"], (y - 227 * S) / (172 * S)))
    im.paste(gradient, (0, 0), mask)
    d = ImageDraw.Draw(im)
    if v["phone_bg"] == "#0D1626":
        rounded(d, (ox + 36, 227, ox + 356, 399), 20, None, v["edge"], 1)

    text(d, (ox + 51, 240), "ΗΜΕΡΗΣΙΟΣ ΣΤΟΧΟΣ", 8.5, v["card_label"], BOLD)
    ring = (ox + 56, 261, ox + 131, 336)
    circle(d, ring, None, v["ring_track"], 6)
    d.arc(rect(ring), -90, 126, fill=rgb(v["ring_fill"]), width=round(6 * S))
    text(d, (ox + 93.5, 294), "36′", 24, "#FFFDF8", SERIF, "mm")
    text(d, (ox + 93.5, 312), "εστίαση", 8, "#CBD5E1", REG, "mm")

    text(d, (ox + 147, 267), "Στόχος 60′", 16, "#FFFDF8", BOLD)
    if v["streak_bg"]:
        rounded(d, (ox + 147, 292, ox + 252, 312), 10, v["streak_bg"])
        circle(d, (ox + 155, 298, ox + 163, 306), v["streak_color"])
        text(d, (ox + 168, 295.5), "3 ημέρες σερί", 9.5, v["streak_color"], BOLD)
        text(d, (ox + 147, 318), "24′ ακόμη για τον στόχο", 8.5, "#CBD5E1")
    else:
        text(d, (ox + 147, 294), "3 ημέρες σερί", 11, v["streak_color"], BOLD)
        text(d, (ox + 147, 313), "Χρόνος εστίασης", 9, "#FFFDF8")

    rounded(d, (ox + 51, 350, ox + 341, 386), 12, v["btn_bg"])
    text(d, (ox + 196, 368), "Έναρξη session  →", 12, v["btn_fg"], BOLD, "mm")

    # Socrates card
    rounded(d, (ox + 36, 417, ox + 356, 530), 18, v["coach_bg"], v["coach_border"], 1)
    circle(d, (ox + 48, 439, ox + 117, 508), v["deep"])
    portrait(d, ox + 53, 445, 59, 63, v["deep"])
    text(d, (ox + 130, 442), "Ο Σωκράτης προτείνει", 11, v["coach_title"], BOLD)
    text(d, (ox + 130, 461), "Πάρε τρεις αργές ανάσες", 10, v["ink"])
    text(d, (ox + 130, 476), "πριν από το επόμενο βήμα.", 10, v["ink"])

    # Weekly strip
    rounded(d, (ox + 36, 547, ox + 356, 638), 17, v["paper"], v["edge"])
    text(d, (ox + 49, 557), "Η εβδομάδα σου", 14, v["ink"], BOLD)
    text(d, (ox + 313, 559), "Recap →", 9, v["coach_title"], BOLD)
    for i, day in enumerate(("Δ", "Τ", "Τ", "Π", "Π", "Σ", "Κ")):
        cx = ox + 60 + i * 45
        text(d, (cx, 586), day, 8, v["muted"], BOLD, "mm")
        filled = i in (3, 4, 5)
        circle(d, (cx - 10, 596, cx + 10, 616), v["day_done_bg"] if filled else v["day_idle_bg"])
        if filled:
            line(d, [(cx - 4, 606), (cx - 1, 609), (cx + 5, 602)], v["day_done_fg"], 1.7)
        else:
            text(d, (cx, 606), str(14 + i), 8, v["muted"], BOLD, "mm")
    text(d, (ox + 49, 623), "Ημερήσια πρόοδος εστίασης", 8, v["muted"])

    # Bottom nav
    rounded(d, (ox + 19, 662, ox + 373, 726), 28, v["nav_bg"])
    rounded(d, (ox + 19, 662, ox + 373, 699), 0, v["nav_bg"])
    line(d, [(ox + 19, 662), (ox + 373, 662)], v["edge"])
    for i, (kind, label) in enumerate((("home", "Σήμερα"), ("focus", "Εστίαση"), ("bars", "Ανασκόπηση"), ("settings", "Ρυθμίσεις"))):
        cx = ox + 63 + i * 89
        if i == 0:
            rounded(d, (cx - 38, 668, cx + 38, 706), 10, v["nav_pill"])
        color = v["nav_active"] if i == 0 else v["muted"]
        icon(d, kind, cx, 680, color)
        text(d, (cx, 697), label, 8.5, color, BOLD if i == 0 else REG, "mm")
    rounded(d, (ox + 172, 717, ox + 220, 720), 2, v["muted"])

    # Swatches footer
    for idx, (lbl, col) in enumerate(v["swatches"]):
        sx = ox + 20 + idx * 120
        rounded(d, (sx, 752, sx + 22, 774), 6, col, "#C5CCD6")
        text(d, (sx + 28, 752), lbl, 9, "#202B3C", BOLD)
        text(d, (sx + 28, 767), col, 8.5, "#526174")


def main():
    im = Image.new("RGBA", (W_TOTAL * S, H_TOTAL * S), rgb("#E8E7E0") + (255,))
    offsets = [24, 434, 844]
    for ox, variant in zip(offsets, VARIANTS):
        draw_phone(im, ox, variant)
    out_path = OUT / "socrates-palette-comparison.png"
    im.convert("RGB").save(out_path, quality=95)
    print(out_path)


if __name__ == "__main__":
    main()
