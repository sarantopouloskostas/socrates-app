# Οδηγός Cloud Deploy — Socrates Backend (Supabase + Render)

Με αυτά τα 3 βήματα (συνολικά ~5 λεπτά, **€0 κόστος**) το FastAPI backend και η βάση PostgreSQL βγαίνουν στο ίντερνετ ώστε να συνδέονται πραγματικά Android κινητά από οπουδήποτε.

---

## Βήμα 1: Δωρεάν PostgreSQL στο Supabase (2 λεπτά)
1. Μπες στο https://supabase.com και κάνε **New Project** (όνομα π.χ. `socrates-db`, βάλε έναν ισχυρό κωδικό βάσης και διάλεξε region Ευρώπης π.χ. `Frankfurt`).
2. Μόλις ετοιμαστεί, πάτα πάνω **Connect** → **Session pooler** (IPv4 compatible) και αντίγραψε το **URI** που μοιάζει με:
   ```text
   postgresql://postgres.<ref>:<PASSWORD>@aws-0-eu-central-1.pooler.supabase.com:5432/postgres
   ```
   *(Το `database.py` μετατρέπει αυτόματα το `postgresql://` σε `postgresql+psycopg://` και φτιάχνει όλους τους πίνακες κατά την πρώτη εκκίνηση!)*

---

## Βήμα 2: Δωρεάν FastAPI στο Render (3 λεπτά)
1. Ανέβασε το project σε ένα GitHub repository (αν δεν το έχεις κάνει ήδη).
2. Μπες στο https://render.com → **New +** → **Web Service** → διάλεξε το repository σου.
   *(Εναλλακτικά: **New + → Blueprint** και το Render διαβάζει αυτόματα το `render.yaml`!)*
3. Ρυθμίσεις (αν το κάνεις χειροκίνητα):
   * **Root Directory:** `backend`
   * **Build Command:** `pip install -r requirements.txt`
   * **Start Command:** `uvicorn app.main:app --host 0.0.0.0 --port $PORT`
4. Στα **Environment Variables** πρόσθεσε:
   * `DATABASE_URL` = το URI που αντέγραψες από το Supabase στο Βήμα 1
   * `JWT_SECRET` = ένα τυχαίο μεγάλο string (π.χ. 32+ χαρακτήρες)
   * `ENVIRONMENT` = `production`
5. Πάτα **Create Web Service**. Σε ~2 λεπτά θα σου δώσει το δημόσιο link σου, π.χ.:
   `https://socrates-api.onrender.com/docs`

*(Σημείωση για το Free plan του Render: αν δεν έχει κίνηση για 15 λεπτά, ο server «κοιμάται» και το πρώτο request κάνει ~30 δευτερόλεπτα να ξυπνήσει — απόλυτα φυσιολογικό για δωρεάν δοκιμές).*

---

## Βήμα 3: Σύνδεση από τα Android κινητά (30 δευτερόλεπτα)
1. Εγκαθιστάς το `app-debug.apk` στο κινητό σου (και στους φίλους σου).
2. Πας **Ρυθμίσεις → Συγχρονισμός με Backend → Server URL → Επεξεργασία**.
3. Βάζεις `https://socrates-api.onrender.com` και πατάς **Αποθήκευση URL & συγχρονισμός**.
4. Έτοιμο! Πλέον το **Cloud Sync**, ο **Adaptive Coach** και η **Παρέα Εστίασης (έως 4 άτομα)** δουλεύουν live από 4G/5G/Wi-Fi.
