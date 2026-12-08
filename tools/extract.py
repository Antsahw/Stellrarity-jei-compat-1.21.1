#!/usr/bin/env python3
"""Extract Stellarity cauldron / altar / consecration recipes + custom item identities
from the (unmodified) Stellarity data pack into one JSON resource for the JEI plugin.

Usage: python3 -I extract.py <datapack/data/stellarity dir> <out.json>
"""
import json, os, re, sys

DP = sys.argv[1]
OUT = sys.argv[2]
FN = os.path.join(DP, "function", "mechanics")
LT = os.path.join(DP, "loot_table")
warn = []


def read_statements(path):
    """Join backslash-continued lines (tolerating trailing spaces), drop comments/blank."""
    out, cur = [], ""
    with open(path, encoding="utf-8") as f:
        for raw in f:
            line = raw.rstrip("\n")
            if not cur and line.strip().startswith("#"):
                continue
            m = re.match(r"^(.*?)\\\s*$", line)
            if m:
                cur += m.group(1).strip() + " "
                continue
            cur += line.strip()
            if cur.strip():
                out.append(cur.strip())
            cur = ""
    if cur.strip():
        out.append(cur.strip())
    return out


# ---------------------------------------------------------------- text helpers
def parse_json_maybe(v):
    if isinstance(v, str):
        try:
            return json.loads(v)
        except Exception:
            return v
    return v


def flatten_text(node, inherit=None, out=None):
    """Flatten a text component into segments: {k|t, f, c, i}."""
    inherit = dict(inherit or {})
    out = [] if out is None else out
    node = parse_json_maybe(node)
    if isinstance(node, list):
        for n in node:
            flatten_text(n, inherit, out)
        return out
    if isinstance(node, str):
        out.append({**{k: v for k, v in inherit.items() if v is not None}, "t": node})
        return out
    if isinstance(node, dict):
        st = dict(inherit)
        if "color" in node:
            st["c"] = node["color"]
        if "italic" in node:
            st["i"] = bool(node["italic"])
        seg = None
        if "translate" in node:
            seg = {"k": node["translate"]}
            if "fallback" in node:
                seg["f"] = node["fallback"]
        elif "text" in node:
            seg = {"t": str(node["text"])}
        if seg is not None:
            seg.update({k: v for k, v in st.items() if v is not None})
            out.append(seg)
        for e in node.get("extra", []):
            flatten_text(e, st, out)
    return out


# ---------------------------------------------------------------- items from loot tables
items = {}          # key -> info
loot_to_key = {}    # "stellarity:items/food/pho" -> key


def first_entry_with_components(table):
    for pool in table.get("pools", []):
        for e in pool.get("entries", []):
            funcs = e.get("functions", [])
            if e.get("type", "minecraft:item") == "minecraft:item":
                return e, funcs
            for ch in e.get("children", []):
                return ch, ch.get("functions", [])
    return None, []


for root, _, files in os.walk(os.path.join(LT, "items")):
    for fn in sorted(files):
        if not fn.endswith(".json"):
            continue
        p = os.path.join(root, fn)
        rel = os.path.relpath(p, LT)[:-5].replace(os.sep, "/")
        loot_id = "stellarity:" + rel
        try:
            with open(p, encoding="utf-8") as f:
                table = json.load(f)
        except Exception as ex:
            warn.append(f"unparsable loot table {rel}: {ex}")
            continue
        entry, funcs = first_entry_with_components(table)
        if not entry or "name" not in entry:
            warn.append(f"no item entry in {rel}")
            continue
        comps, lore = {}, None
        for fx in funcs:
            fname = fx.get("function", "").replace("minecraft:", "")
            if fname == "set_components":
                comps.update(fx.get("components", {}))
            elif fname == "set_lore":
                lore = fx.get("lore")
        comps = {k.replace("minecraft:", ""): v for k, v in comps.items()}
        cd = parse_json_maybe(comps.get("custom_data", {}))
        if not isinstance(cd, dict):
            cd = {}
        key = cd.get("stellarity.special_item") or ("loot:" + rel)
        if key in items:  # several variants share one special_item id (armor pieces, tools)
            key = key + "/" + rel.rsplit("/", 1)[-1]
        info = {"base": entry["name"], "loot": loot_id}
        if "custom_model_data" in comps:
            cmd = comps["custom_model_data"]
            info["cmd"] = cmd if isinstance(cmd, int) else cmd.get("value", cmd) if isinstance(cmd, dict) else cmd
        if cd:
            info["data"] = cd
        if "item_name" in comps:
            segs = flatten_text(comps["item_name"])
            if segs:
                info["name"] = segs[0]
        food = comps.get("food")
        if isinstance(food, dict):
            info["food"] = {
                "n": food.get("nutrition", 0),
                "s": food.get("saturation", 0),
                "always": bool(food.get("can_always_eat", False)),
            }
        if comps.get("rarity") or comps.get("minecraft:rarity"):
            info["rarity"] = comps.get("rarity") or comps.get("minecraft:rarity")
        if lore:
            lines = []
            for ln in lore:
                lines.append(flatten_text(ln, {"i": False}))
            info["lore"] = lines
        if key in items:
            warn.append(f"duplicate item key {key} ({loot_id} vs {items[key]['loot']})")
        items[key] = info
        loot_to_key[loot_id] = key


def loot_item(loot_id):
    k = loot_to_key.get(loot_id)
    if not k:
        warn.append(f"unresolved loot table {loot_id}")
    return k


def ref(s):
    """Reference to an ingredient/result: special item key or vanilla id."""
    s = s.strip()
    if s in items:
        return {"s": s}
    if ":" in s:
        return {"v": s}
    return {"v": "minecraft:" + s}


# ---------------------------------------------------------------- cauldron
cauldron = []
for st in read_statements(os.path.join(FN, "cauldron_crafting/crafting/checks.mcfunction")):
    m = re.search(r"ingredients:\[([^\]]*)\]", st)
    if not m:
        continue
    names = re.findall(r'"([^"]+)"', m.group(1))
    counts, order = {}, []
    for n in names:
        base = re.sub(r"_\d+$", "", n)
        if base not in counts:
            counts[base] = 0
            order.append(base)
        counts[base] += 1
    r1 = re.search(r'results/loot_table \{loot:"([^"]+)",breath:(\d+)\}', st)
    r2 = re.search(r'results/item \{item:"([^"]+)",breath:(\d+)\}', st)
    if r1:
        k = loot_item(r1.group(1))
        res = {"s": k} if k else None
        breath = int(r1.group(2))
    elif r2:
        res, breath = {"v": r2.group(1)}, int(r2.group(2))
    else:
        warn.append("cauldron rule without result: " + st[:80])
        continue
    ings = []
    for b in order:
        r = ref(b)
        if "v" in r and r["v"] not in ("minecraft:" + b, b):
            pass
        ings.append({**r, "n": counts[b]})
    # sanity: every non-vanilla name should resolve to a special item
    for i in ings:
        if "v" in i and not i["v"].startswith("minecraft:"):
            warn.append("cauldron ingredient not minecraft: " + i["v"])
    if res:
        cauldron.append({"in": ings, "out": res, "breath": breath})

# ---------------------------------------------------------------- altar
altar = []


def altar_result_tables(func_path):
    """loot tables spawned by a result function; flag whether enchants/trim are carried over."""
    full = os.path.join(DP, "function", func_path + ".mcfunction")
    if not os.path.exists(full):
        warn.append("missing altar function " + func_path)
        return [], False
    txt = open(full, encoding="utf-8").read()
    loots = re.findall(r"loot spawn [^\n]*? loot (\S+)", txt)
    return loots, ("aota.enchants set from" in txt)


rule_dirs = ["items", "shulker_tools", "armor"]
for d in rule_dirs:
    base = os.path.join(FN, "altar_of_accursed/crafting", d)
    for root, _, files in os.walk(base):
        for fn in sorted(files):
            if fn != "checks.mcfunction":
                continue
            for st in read_statements(os.path.join(root, fn)):
                if "stellarity.aota." not in st or "run function" not in st:
                    continue
                reqs = []
                for tm in re.finditer(r"tag=stellarity\.aota\.([a-z0-9_]+)\.([a-z0-9_]+)(?:,scores=\{stellarity\.aota\.count=(\d+)\})?\]", st):
                    ns, name, cnt = tm.group(1), tm.group(2), int(tm.group(3) or 1)
                    if ns == "minecraft":
                        reqs.append({"v": "minecraft:" + name, "n": cnt})
                    elif name in items:
                        reqs.append({"s": name, "n": cnt})
                    else:
                        warn.append(f"altar input {ns}:{name} unresolved")
                        reqs.append({"s": name, "n": cnt})
                fm = re.search(r"run\s+function\s+stellarity:(\S+)", st)
                loots, keeps = altar_result_tables(fm.group(1))
                if not loots:
                    warn.append("altar rule w/o loot result: " + fm.group(1))
                    continue
                k = loot_item(loots[0])
                if k:
                    altar.append({"in": reqs, "out": {"s": k}, "keeps": keeps, "src": fm.group(1)})

# dye elytra
dye_dir = os.path.join(FN, "altar_of_accursed/crafting/dye_elytra")
colors = sorted(f[:-11] for f in os.listdir(os.path.join(dye_dir, "colors")) if f.endswith(".mcfunction"))
elytra_dyes = [c for c in colors]
dye_extra = []
for st in read_statements(os.path.join(dye_dir, "checks.mcfunction")):
    m = re.search(r"tag=stellarity\.aota\.minecraft\.(\w+)", st)
    c = re.search(r"colors/(\w+)", st)
    if m and c:
        dye_extra.append((m.group(1), c.group(1)))
uncolor_txt = open(os.path.join(dye_dir, "uncolor.mcfunction"), encoding="utf-8").read() if os.path.exists(os.path.join(dye_dir, "uncolor.mcfunction")) else ""

# ---------------------------------------------------------------- consecration
tag_inputs = {}
for st in read_statements(os.path.join(FN, "consecration/tags.mcfunction")):
    m_id = re.search(r'id:"(?:minecraft:)?([a-z0-9_]+)"', st)
    m_tag = re.search(r'item_tag set value "stellarity\.consecration\.([a-z0-9_.]+)"', st)
    if m_id and m_tag:
        tag_inputs.setdefault(m_tag.group(1), []).append("minecraft:" + m_id.group(1))
    elif m_tag or m_id:
        warn.append("consecration tag stmt partially parsed: " + st[:90])

consecration = []
for st in read_statements(os.path.join(FN, "consecration/checks.mcfunction")):
    m = re.search(r"tag=stellarity\.consecration\.([a-z0-9_.]+)\]", st)
    if not m:
        continue
    tag = m.group(1)
    ins = tag_inputs.get(tag)
    if not ins:
        warn.append(f"consecration tag {tag} has no input items")
        continue
    c = re.search(r"convert_to \{item:\"([a-z0-9_:]+)\"\}", st)
    d = re.search(r"drops/([a-z_]+)$", st)
    if c:
        out = {"v": c.group(1) if ":" in c.group(1) else "minecraft:" + c.group(1)}
    elif d:
        dropfile = os.path.join(FN, "consecration/drops", d.group(1) + ".mcfunction")
        loot = re.search(r"loot spawn [^\n]*? loot (\S+)", open(dropfile, encoding="utf-8").read())
        k = loot_item(loot.group(1)) if loot else None
        if not k:
            continue
        out = {"s": k}
    else:
        warn.append("consecration rule unparsed: " + st[:90])
        continue
    special_only = tag in ("golden_carrot", "poisonous_potato", "chorus_fruit", "sweet_berries", "beetroot", "rabbit_stew", "enchanted_golden_apple")
    consecration.append({"tag": tag, "in": [{"v": i} for i in ins], "out": out})

out = {
    "items": items,
    "cauldron": cauldron,
    "altar": altar,
    "elytra_dyes": dye_extra,
    "consecration": consecration,
}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(out, f, indent=1, ensure_ascii=False)

print(f"items={len(items)} cauldron={len(cauldron)} altar={len(altar)} elytra_dyes={len(dye_extra)} consecration={len(consecration)}")
print("uncolor.mcfunction:", uncolor_txt[:300].replace("\n", " | "))
for w in warn:
    print("WARN", w)
