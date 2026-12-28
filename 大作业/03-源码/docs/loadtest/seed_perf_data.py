import sys
from datetime import date, timedelta
from pathlib import Path

uid = int(sys.argv[1])
out = Path(sys.argv[2])
total = 10000
base = date.fromisoformat(sys.argv[3]) if len(sys.argv) > 3 else date(2026, 12, 23)

strength_types = ["CHEST", "BACK", "LEG", "SHOULDER"]
rows = []
for i in range(total):
    d = base - timedelta(days=i % 30)
    if i % 5 == 0:
        category = "CARDIO"
        t = "RUNNING" if i % 10 == 0 else "CYCLING"
        title = "压测有氧训练"
        distance = f"{3 + (i % 7):.2f}"
        sets = "NULL"
        reps = "NULL"
        weight = "NULL"
        duration = 25 + (i % 20)
    else:
        category = "STRENGTH"
        t = strength_types[i % len(strength_types)]
        title = "压测训练"
        distance = "NULL"
        sets = str(3 + (i % 3))
        reps = str(8 + (i % 5))
        weight = f"{20 + (i % 80):.2f}"
        duration = 35 + (i % 25)
    calories = 200 + (i % 300)
    intensity = 6 + (i % 4)
    rows.append(
        f"({uid},'{title}','{category}','{t}','{d.isoformat()}',{duration},{distance},"
        f"{sets},{reps},{weight},{calories},{intensity},'perf-loadtest-{i}',"
        f"'{base.isoformat()} 09:00:00.000000','{base.isoformat()} 09:00:00.000000')"
    )

cols = ("user_id,title,category,type,training_date,duration_minutes,distance_km,"
        "sets,reps,weight_kg,calories,intensity,notes,created_at,updated_at")
with out.open("w", encoding="utf-8") as f:
    batch = 500
    for start in range(0, total, batch):
        f.write(f"INSERT INTO training_record ({cols}) VALUES\n")
        f.write(",\n".join(rows[start:start + batch]))
        f.write(";\n")
print(f"generated {total} rows for user {uid} -> {out}")
