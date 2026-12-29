"""Everything the wiki takes from Lifepath itself.

Reads the newest released version (the git tag), not the working tree, so the
wiki never describes something that players cannot download yet. Set WIKI_REF
to build from another tag or commit.
"""
import hashlib
import html
import io
import json
import os
import re
import subprocess
import tarfile
from pathlib import Path

import yaml
from PIL import Image

import sys
sys.path.insert(0, str(Path(__file__).parent))
import facts  # noqa: E402

DATA = "common/src/main/resources/data/lifepath/"
GUI = "common/src/main/resources/assets/lifepath/textures/gui/"
LOGO = "common/src/main/resources/assets/lifepath/icon.png"
# Colour band of the skill pages
GROUPS = {"Gathering": "#6b9a45", "Making": "#c98d2c", "Fighting": "#c9354a",
          "People and knowledge": "#6f7fd0"}
LANG = "common/src/main/lang/en_us.yaml"
RANKS = [(0, "Untrained"), (1, "Novice"), (20, "Apprentice"), (40, "Skilled"),
         (60, "Expert"), (80, "Master"), (95, "Legendary")]
E = html.escape


def slug(text):
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


class Wiki:
    def __init__(self, root):
        self.root = Path(root)
        self.repo = self.root.parent
        self.ref = os.environ.get("WIKI_REF") or self.newest_release()
        self.version = self.ref.removeprefix("v")
        self.tree = self.read_ref()
        self.lang = yaml.safe_load(self.tree[LANG])
        self.skills_text = self.content("skills.yml")
        for kind in ("species", "specialization", "skill", "ability", "attunement",
                     "condition", "morph_form", "xp_source", "gate", "diet"):
            setattr(self, kind, self.domain(kind))
        self.check_written_facts()

    # ---- reading -------------------------------------------------------

    def git(self, *args):
        return subprocess.run(["git", "-C", str(self.repo), *args],
                              check=True, capture_output=True).stdout

    def newest_release(self):
        tags = self.git("tag", "--list", "v*", "--sort=-v:refname").decode().split()
        plain = [t for t in tags if re.fullmatch(r"v\d+\.\d+\.\d+", t)]
        if not plain:
            raise SystemExit("No release tag found. Fetch the tags: git fetch --tags")
        return plain[0]

    def read_ref(self):
        tar = tarfile.open(fileobj=io.BytesIO(self.git(
            "archive", self.ref, DATA, GUI, LANG, "docs/CONFIGURATION.md")))
        return {m.name: tar.extractfile(m).read() for m in tar if m.isfile()}

    def content(self, name):
        return yaml.safe_load((self.root / "content" / name).read_text("utf-8"))

    def domain(self, kind):
        """Files directly in the folder of a domain, by name."""
        out = {}
        for path, raw in self.tree.items():
            rest = path.removeprefix(f"{DATA}{kind}/")
            if rest != path and "/" not in rest and rest.endswith(".json"):
                out[rest[:-5]] = json.loads(raw)
        return dict(sorted(out.items()))

    def tag(self, registry, ref):
        path = f"{DATA}tags/{registry}/{ref.split(':')[-1]}.json"
        return [v if isinstance(v, str) else v["id"]
                for v in json.loads(self.tree[path])["values"]]

    def check_written_facts(self):
        """facts.WRITTEN is prose. If the data under it changes, somebody must read it again."""
        path = self.root / "content" / "checked.json"
        now = {k: hashlib.sha1(json.dumps(
            {x: y for x, y in self.ability[k].items() if x not in ("icon", "description")},
            sort_keys=True).encode()).hexdigest()[:12] for k in sorted(facts.WRITTEN)}
        if os.environ.get("WIKI_ACCEPT"):
            path.write_text(json.dumps(now, indent=1) + "\n")
        known = json.loads(path.read_text()) if path.exists() else {}
        changed = [k for k in now if known.get(k) != now[k]]
        if changed:
            raise SystemExit(
                "The data of these abilities changed: " + ", ".join(changed)
                + "\nRead their text in WRITTEN in wiki/facts.py again, correct it, then build "
                "once with WIKI_ACCEPT=1.")

    def label(self, kind, key, fallback=None):
        d = getattr(self, kind).get(key, {}) if hasattr(self, kind) else {}
        return self.lang.get(f"lifepath.{kind}.{key}.name") or d.get("display_name") \
            or fallback or key.replace("_", " ").title()

    # ---- pieces of HTML ------------------------------------------------

    def icon_path(self, domain, key):
        own = self.root / "content" / "icons" / domain / f"{key}.png"
        if own.exists() or f"{GUI}{domain}/{key}.png" in self.tree:
            return f"icons/{domain}/{key}.png"
        return None

    def ability_icon(self, key):
        path = self.icon_path("ability", key)
        if path:
            return path
        ref = self.ability[key].get("icon", "")
        if "/" in ref and ":" not in ref and self.icon_path(*ref.split("/")):
            return f"icons/{ref}.png"
        for trade, d in self.specialization.items():
            if f"lifepath:{key}" in d.get("signature", []):
                return self.trade_icon(trade)
        for species, d in self.species.items():
            if f"lifepath:{key}" in d.get("passive_abilities", []) + d.get("active_abilities", []):
                return f"icons/species/{species}.png"
        return "icons/placeholder/ability.png"

    def img(self, link, path, size=32, cls=""):
        return (f'<img class="px {cls}" src="{link(path)}" width="{size}" height="{size}" '
                f'alt="" loading="lazy">')

    def m_icon(self, link, ref, size=32):
        return self.img(link, f"icons/{ref}.png", size)

    def m_version(self, link):
        return self.version

    def m_picture(self, link, name, caption, alt):
        """A picture made in Blender, from content/pictures. Never call it a screenshot."""
        return self.m_shot(link, f"../pictures/{name}", caption, alt).replace("shots/../", "")

    def m_shot(self, link, name, caption, alt=None):
        """A real screenshot from docs/promo/gallery."""
        return (f'<figure class="shot"><a href="{link(f"shots/{name}.webp")}">'
                f'<img src="{link(f"shots/{name}.webp")}" width="1280" height="720" '
                f'loading="lazy" alt="{E(alt or caption)}"></a>'
                f'<figcaption>{E(caption)}</figcaption></figure>')

    def card(self, link, key, level=3, where=""):
        """One ability: icon, name, how it is used, what it does."""
        spec = self.ability[key]
        kind = spec["trigger"]["type"]
        cooldown = spec.get("cooldown", {}).get("seconds")
        tag = "Press G" if kind == "active" else "When you hit" if kind == "damage_dealt" else ""
        rest = f"{facts.num(cooldown)} s cooldown" if cooldown else ""
        tags = "".join(f'<span class="tag{" tag-key" if t == "Press G" else ""}">{t}</span>'
                       for t in (tag, rest, where) if t)
        text = facts.text(key, spec)
        return (f'<div class="ability">{self.img(link, self.ability_icon(key), 48)}<div>'
                f'<h{level} id="{slug(self.label("ability", key))}">'
                f'{E(self.label("ability", key))}</h{level}>{tags}<p>{E(text)}</p></div></div>')

    def m_ability(self, link, *keys):
        return '\n<div class="abilities">' + "".join(self.card(link, k) for k in keys) + "</div>\n"

    # ---- lists used by several pages -----------------------------------

    def split_species(self):
        open_, hidden = [], []
        for key, d in self.species.items():
            (hidden if d.get("visibility") == "hidden" else open_).append(key)
        return open_, hidden

    def m_species_cards(self, link, which="open"):
        keys = self.split_species()[0 if which == "open" else 1]
        out = []
        for key in keys:
            text = self.species_text(key)
            out.append(
                f'<a class="card face-card" href="{link(f"species/{key}/")}" '
                f'style="--c:{text["colour"]}">{self.img(link, f"icons/species/{key}.png", 64)}'
                f'<span><b>{E(self.label("species", key))}</b><span>{E(text["short"])}</span></span></a>')
        return f'\n<div class="cards">{"".join(out)}</div>\n'

    def m_skill_cards(self, link):
        groups = {}
        for key in self.skill:
            groups.setdefault(self.skills_text[key]["group"], []).append(key)
        out = []
        for name in GROUPS:
            cards = "".join(
                f'<a class="card" href="{link(f"skills/{k}/")}">{self.img(link, f"icons/skill/{k}.png", 48)}'
                f'<span><b>{E(self.label("skill", k))}</b><span>{E(self.skills_text[k]["short"])}'
                f'</span></span></a>' for k in groups.pop(name))
            out.append(f"\n## {name}\n\n<div class=\"cards\">{cards}</div>\n")
        assert not groups, groups
        return "".join(out)

    def m_active_abilities(self, link):
        """Every ability on the G key, with where it comes from."""
        owner = {}
        for key, d in self.species.items():
            for a in d.get("active_abilities", []):
                owner[a.split(":")[1]] = (self.label("species", key), f"species/{key}/")
        for key, d in self.attunement.items():
            for a in d["abilities"]:
                owner[a.split(":")[1]] = (f"{self.label('attunement', key)} attunement",
                                          f"attunements/#{key}")
        rows = []
        for key, spec in self.ability.items():
            if spec["trigger"]["type"] != "active":
                continue
            who, where = owner[key]
            rows.append((who, f'<tr><td>{self.img(link, self.ability_icon(key), 24)} '
                         f'{E(self.label("ability", key))}</td><td><a href="{link(where)}">{E(who)}</a></td>'
                         f'<td>{E(facts.text(key, spec))}</td>'
                         f'<td>{facts.num(spec["cooldown"]["seconds"])} s</td></tr>'))
        return ('\n<div class="stack"><div class="scroll"><table><thead><tr><th>Ability</th><th>From</th><th>What it does</th>'
                '<th>Cooldown</th></tr></thead><tbody>' + "".join(r for _, r in sorted(rows))
                + "</tbody></table></div></div>\n")

    def m_forms(self, link):
        rows = []
        for key, d in self.morph_form.items():
            s = {k.split(".")[-1]: v for k, v in d["stats"].items()}
            speed = s["movement_speed"] / 0.1
            rows.append(f'<tr><td>{self.img(link, f"icons/morph/{key}.png", 24)} {E(d["display_name"])}</td>'
                        f'<td>{facts.num(s["max_health"] / 2)}</td><td>{facts.num(s["attack_damage"])}</td>'
                        f'<td>{facts.num(speed)}×</td></tr>')
        return ('\n<div class="scroll"><table><thead><tr><th>Animal</th><th>Hearts</th><th>Attack damage</th>'
                '<th>Speed of a normal player</th></tr></thead><tbody>' + "".join(rows)
                + "</tbody></table></div>\n")

    def m_specializations(self, link):
        out = ['<div class="scroll"><table><thead><tr><th>Specialization</th><th>Main skill</th>'
               '<th>Also trains</th><th>Extra</th></tr></thead><tbody>']
        for key, d in self.specialization.items():
            starts = d.get("starting_skills", {})
            main = max(starts, key=starts.get).split(":")[1] if starts else None
            also = [k.split(":")[1] for k in starts if k.split(":")[1] != main]
            links = lambda ks: ", ".join(
                f'<a href="{link(f"skills/{k}/")}">{E(self.label("skill", k))}</a>' for k in ks)
            extra = "".join(E(self.label("ability", a.split(":")[1])) for a in d.get("signature", []))
            out.append(f'<tr><td>{self.img(link, self.trade_icon(key), 24)} '
                       f'<a href="#{key}">{E(self.label("specialization", key))}</a></td>'
                       f'<td>{links([main]) if main else "none"}</td><td>{links(also)}</td><td>{extra}</td></tr>')
        out.append("</tbody></table></div>\n")
        for key, d in self.specialization.items():
            out.append(self.trade(link, key, d))
        return "\n" + "\n".join(out)

    def trade_icon(self, key):
        if key == "wanderer":
            return "icons/specialization/wanderer.png"
        starts = self.specialization[key]["starting_skills"]
        return f"icons/skill/{max(starts, key=starts.get).split(':')[1]}.png"

    def trade(self, link, key, d):
        strip = lambda m: {k.split(":")[1]: v for k, v in d.get(m, {}).items()}
        starts, apt, xp, floor, decay = map(strip, (
            "starting_skills", "aptitudes", "xp_modifiers", "protected_floors", "decay_modifiers"))
        lines = [f'\n### {self.label("specialization", key)} {{ #{key} }}\n']
        if key == "wanderer":
            lines.append("No starting levels, no faster skill and no protected skill. In return, "
                         "training many skills at once costs you only half the extra decay "
                         "(see [Decay](levelling.md#decay)).\n")
            return "\n".join(lines)
        lines.append("| Skill | Starts at | Aptitude | Learns | Forgets | Never falls below |\n|---|---|---|---|---|---|")
        for k in dict.fromkeys([*starts, *apt]):
            faster = f"{facts.num((xp[k] - 1) * 100)}% faster" if k in xp else "normal"
            slower = f"{facts.num(decay[k] * 100)}% slower" if k in decay else "normal"
            low = str(max(floor.get(k, 0), 25))
            lines.append(f"| [{self.label('skill', k)}](skills/{k}.md) | {starts.get(k, 0)} | "
                         f"{apt.get(k, 'b').upper()} | {faster} | {slower} | {low} |")
        extra = []
        if "capacity_multiplier" in d:
            extra.append(f"Carries {facts.num((d['capacity_multiplier'] - 1) * 100)}% more weight, "
                         "where [weight](servers/hardcore.md#weight) is on.")
        lines.append("")
        lines += [x + "\n" for x in extra]
        if d.get("signature"):
            lines.append(self.m_ability(link, *(a.split(":")[1] for a in d["signature"])).strip() + "\n")
        return "\n".join(lines)

    def m_settings(self, link, name):
        """One table of docs/CONFIGURATION.md. A test in the mod keeps that file true."""
        text = self.tree["docs/CONFIGURATION.md"].decode()
        part = re.search(rf"^## `{name}\.toml`\n(.*?)(?=^## |\Z)", text, re.S | re.M)[1]
        rows = re.findall(r"^\| `(\w+)` \| (.*?) \| (.*?) \| (.*) \|$", part, re.M)
        code = lambda s: re.sub(r"`([^`]*)`", lambda m: f"<code>{E(m[1])}</code>", E(s, False)) \
            .replace("a list of item ids such as \"minecraft:beef\", item tags such as "
                     "\"#c:foods/raw_meat\", or ids with * as a wildcard such as \"alexsmobs:*\"",
                     "a list of items")
        out = []
        for key, default, allowed, what in rows:
            out.append(f'<div class="setting" id="{name}-{key}"><h3 id="{name}.{key}"><code>{name}.{key}</code></h3>'
                       f'<p>{code(what)}</p><p class="meta">Default {code(default)} '
                       f'<span>Allowed: {code(allowed)}</span></p></div>')
        assert out, name
        return "\n" + "\n".join(out) + "\n"

    def m_gates(self, link):
        """Hardcore level gates, vanilla things only, by skill."""
        words = {"break": "Mine", "use": "Use", "attack": "Fight with", "equip": "Wear",
                 "interact": "Handle"}
        rows = []
        for key, gate in self.gate.items():
            skill = gate["skill"].split(":")[1]
            for how, tiers in gate.items():
                if how == "skill":
                    continue
                for tag, level in tiers.items():
                    reg = {"break": "block", "interact": "entity_type"}.get(how, "item")
                    names = self.vanilla(self.tag(reg, tag))
                    if names:
                        rows.append((self.label("skill", skill), skill, level, words[how], names))
        out = {}
        for label, skill, level, how, names in rows:
            out.setdefault((label, skill, level, names), []).append(how)
        body = "".join(
            f'<tr><td><a href="{link(f"skills/{s}/")}">{E(l)}</a></td><td>{lv}</td>'
            f'<td>{E(" and ".join(dict.fromkeys(how)).capitalize())}: {E(names)}</td></tr>'
            for (l, s, lv, names), how in sorted(out.items()))
        return ('\n<div class="scroll"><table><thead><tr><th>Skill</th><th>Level</th><th>Needed to</th></tr></thead>'
                f"<tbody>{body}</tbody></table></div>\n")

    def vanilla(self, refs):
        names = [facts.name(r.lstrip("#")) for r in refs if r.lstrip("#").startswith("minecraft:")]
        sets = {}
        for n in names:
            m = re.fullmatch(r"(.+) (helmet|chestplate|leggings|boots)", n)
            sets.setdefault(m[1] + " armor" if m and m[1] != "turtle" else n, None)
        names = [n for n in sets if not re.search(r" (slab|stairs|wall|pillar)$", n)]
        if len(names) > 10:
            names = names[:9] + ["more blocks like these"]
        return ", ".join(names)

    # ---- generated pages -----------------------------------------------

    def species_text(self, key):
        raw = (self.root / "content" / "species" / f"{key}.md").read_text("utf-8")
        head, body = re.match(r"---\n(.*?)\n---\n(.*)", raw, re.S).groups()
        return {**yaml.safe_load(head), "body": body.strip()}

    def nav(self, name):
        if name == "species":
            open_, hidden = self.split_species()
            return [{self.label("species", k): f"species/{k}.md"} for k in open_ + hidden]
        if name == "skills":
            return [{self.label("skill", k): f"skills/{k}.md"} for k in self.skill]
        raise KeyError(name)

    def nav_icon(self, url):
        """Small picture beside a page in the menu."""
        kind, _, key = url.strip("/").partition("/")
        domain = {"species": "species", "skills": "skill"}.get(kind)
        return self.icon_path(domain, key) if domain and key else None

    def faces(self):
        """All species for the front page, the secret ones last."""
        open_, hidden = self.split_species()
        return [{"name": self.label("species", k), "url": f"species/{k}/",
                 "icon": f"icons/species/{k}.png", "colour": self.species_text(k)["colour"],
                 "hidden": k in hidden} for k in open_ + hidden]

    def pages(self):
        out = {f"species/{k}.md": self.species_page(k) for k in self.species}
        out.update({f"skills/{k}.md": self.skill_page(k) for k in self.skill})
        return out

    def species_page(self, key):
        d, t = self.species[key], self.species_text(key)
        name = self.label("species", key)
        ids = lambda f: [a.split(":")[1] for a in d.get(f, [])]
        meta = {"title": name, "description": t["short"], "template": "species.html",
                "species": key, "colour": t["colour"], "hidden": d.get("visibility") == "hidden",
                "keywords": t.get("keywords", []) + ["species", "race"],
                "good": t["good"], "bad": t["bad"]}
        md = ["---\n" + yaml.safe_dump(meta, allow_unicode=True, sort_keys=False) + "---\n"]
        if meta["hidden"]:
            md.append(f'## How to unlock it {{ #unlock }}\n\n{t["unlock"]}\n')
        pic = self.root / f"content/pictures/species-{key}.webp"
        if pic.exists():
            captions = yaml.safe_load((pic.parent / "species.yml").read_text("utf-8"))
            caption, alt = captions[key]
            md.append(f'{{{{ picture("species-{key}", "{caption}", "{alt}") }}}}\n')
        md.append(f'## How it plays {{ #play }}\n\n{t["body"]}\n')
        call = lambda ks: "{{ ability(" + ", ".join(f'"{k}"' for k in ks) + ") }}"
        if ids("active_abilities"):
            md.append(f'## Abilities you use {{ #active }}\n\n{call(ids("active_abilities"))}\n')
        md.append(f'## Always working {{ #passive }}\n\n{call(ids("passive_abilities"))}\n')
        if d.get("min_aptitudes"):
            s, g = next(iter(d["min_aptitudes"].items()))
            s = s.split(":")[1]
            md.append(f"Your [{self.label('skill', s)}](../skills/{s}.md) aptitude is never below "
                      f"{g.upper()}, whatever your specialization says "
                      "([what aptitude does](../levelling.md#aptitude)).\n")
        if d.get("capacity_multiplier"):
            md.append(f"You carry {facts.num((d['capacity_multiplier'] - 1) * 100)}% more, on servers "
                      "where [weight](../servers/hardcore.md#weight) is on.\n")
        for extra in ("meter", "food"):
            if t.get(extra):
                head = {"meter": t.get("meter_title", "Your meter"), "food": "What you can eat"}[extra]
                md.append(f"## {head} {{ #{extra} }}\n\n{t[extra]}\n")
        md.append("## Ids for admins { #ids }\n\n"
                  f"`/lifepath species set <player> lifepath:{key}` gives a player this species. "
                  "All commands are on the [commands page](../servers/commands.md).\n")
        return "\n".join(md)

    def skill_page(self, key):
        d, t = self.skill[key], self.skills_text[key]
        name = self.label("skill", key)
        meta = {"title": name, "description": t["short"], "template": "skill.html", "skill": key,
                "colour": GROUPS[t["group"]],
                "keywords": t.get("keywords", []) + ["skill", "level", "xp"]}
        md = ["---\n" + yaml.safe_dump(meta, allow_unicode=True, sort_keys=False) + "---\n",
              f'## How to level it {{ #level }}\n\n{t["how"].strip()}\n']
        table = self.xp_table(key)
        if table:
            md.append("| What you do | XP |\n|---|---|\n" + "\n".join(f"| {a} | {b} |" for a, b in table)
                      + "\n\nThese are the raw amounts. On standard servers everything is multiplied by 5, "
                      "and by up to 4 more in your first 20 levels "
                      "([how levelling works](../levelling.md)).\n")
        starts = [(k, s["starting_skills"]) for k, s in self.specialization.items()
                  if f"lifepath:{key}" in s.get("starting_skills", {})]
        if starts:
            starts.sort(key=lambda x: -x[1][f"lifepath:{key}"])
            md.append("Specializations that start with it: " + ", ".join(
                f"[{self.label('specialization', k)}](../specializations.md#{k}) "
                f"(level {v[f'lifepath:{key}']})" for k, v in starts) + ".\n")
        if t.get("extra"):
            md.append(t["extra"].strip() + "\n")
        md.append(f"## Perks {{ #perks }}\n\n<div class=\"perks\" markdown>\n\n{self.perk_table(d)}\n\n</div>\n")
        total = self.total_at_100(d)
        if total:
            md.append("All perks work at the same time and their numbers add up. At level 100 the "
                      f"lasting ones come to:\n\n" + "\n".join(f"- {x}" for x in total) + "\n")
        return "\n".join(md)

    def xp_table(self, key):
        """XP per action, vanilla content only, in words from content/xp_names.yml."""
        names = self.content("xp_names.yml")
        rows = []
        for source, src in self.xp_source.items():
            if src["skill"] != f"lifepath:{key}":
                continue
            own = names.get(source, {})
            for field in ("per_subject", "per_tag"):
                for ref, xp in src.get(field, {}).items():
                    if ref.split(":")[0] not in ("minecraft", "lifepath") or "potion/" in ref:
                        continue  # other mods; potion kinds never apply, the bottle decides
                    label = own.get(ref, names["any"].get(ref))
                    if label is None:
                        if field == "per_tag":
                            raise KeyError(f"content/xp_names.yml has no words for {source} {ref}")
                        label = facts.name(ref).capitalize()
                    rows.append((label, xp))
            rows.append((names["base"].get(source), src["base_xp"]))
        rows = sorted(((a, x) for a, x in rows if a), key=lambda r: -r[1])
        return [(a, facts.num(x)) for a, x in dict.fromkeys(rows)]

    def perk_table(self, d):
        rows = ["| Level | Perk | What it does |\n|---|---|---|"]
        for m in d["milestones"]:
            for i, ref in enumerate(m["effects"]):
                a = ref.split(":")[1]
                rows.append(f"| {m['level'] if i == 0 else ''} | **{self.label('ability', a)}** | "
                            f"{facts.text(a, self.ability[a])} |")
        return "\n".join(rows)

    def total_at_100(self, d):
        """Sum of the unconditional attribute perks: they all stack."""
        add, mult, order = {}, {}, []
        for m in d["milestones"]:
            for ref in m["effects"]:
                spec = self.ability[ref.split(":")[1]]
                if spec.get("conditions"):
                    continue
                for a in spec["actions"]:
                    if a["type"] != "lifepath:modify_attribute":
                        continue
                    k = a["attribute"]
                    if k not in order:
                        order.append(k)
                    into = add if a["operation"] == "add_value" else mult
                    into[k] = into.get(k, 0) + a["value"]
        out = []
        for k in order:
            if k.endswith("block_break_speed"):
                total = (1 + add.get(k, 0)) * (1 + mult.get(k, 0)) - 1
                out.append(facts.attribute(k, "add_multiplied_base", round(total, 2)))
            elif k in add:
                v = add[k]
                if k.endswith("knockback_resistance") or k.endswith("_efficiency") \
                        and "mining" not in k:
                    v = min(v, 1)
                out.append(facts.attribute(k, "add_value", v))
            else:
                out.append(facts.attribute(k, "add_multiplied_base", mult[k]))
        return [x[:1].upper() + x[1:] for x in out]

    # ---- generated files -----------------------------------------------

    def files(self):
        out = {}
        for path, raw in self.tree.items():
            if path.startswith(GUI):
                out["icons/" + path.removeprefix(GUI)] = raw
        icons = self.root / "content" / "icons"
        for f in icons.rglob("*.png"):
            out["icons/" + f.relative_to(icons).as_posix()] = f.read_bytes()
        for f in sorted((self.root / "content" / "pictures").glob("*.webp")):
            out[f"pictures/{f.name}"] = f.read_bytes()
        # The logo comes from the mod as it is in this branch: redraw it there
        # and the wiki follows.
        logo = Image.open(self.repo / LOGO).convert("RGBA")
        out["logo.png"] = png(logo.resize((128, 128), Image.NEAREST))
        for f in sorted((self.repo / "docs/promo/gallery").glob("*.jpg")):
            shot = Image.open(f).convert("RGB").resize((1280, 720), Image.LANCZOS)
            buf = io.BytesIO()
            shot.save(buf, "WEBP", quality=80)
            out[f"shots/{f.stem}.webp"] = buf.getvalue()
        return out


def png(image):
    buf = io.BytesIO()
    image.save(buf, "PNG", optimize=True)
    return buf.getvalue()
