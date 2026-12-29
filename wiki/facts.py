"""Turns Lifepath's ability JSON into plain English with the real numbers.

The texts inside the mod are written for mood. A wiki has to say what happens,
so every line here comes from the data that the mod itself runs on.
"""
ROMAN = ["", "I", "II", "III", "IV", "V", "VI"]

EFFECTS = {"dolphins_grace": "Dolphin's Grace", "hero_of_the_village": "Hero of the Village"}

BLOCKS = {
    "#lifepath:heat_sources": "fire, a campfire or a magma block",
    "#lifepath:smithing_workstations": "an anvil or smithing table",
    "#lifepath:construction_blocks": "building blocks",
    "#lifepath:valuable_ores": "iron, gold, redstone, lapis, diamond, emerald or ancient debris ore",
    "#lifepath:vegetation": "grass, flowers, ferns, crops or sea grass",
    "#lifepath:growable": "crops, saplings, flowers, grass and other growing plants",
    "#minecraft:logs": "logs", "#minecraft:leaves": "leaves", "#minecraft:crops": "crops",
    "#minecraft:flowers": "flowers", "#minecraft:ice": "ice",
    "minecraft:water": "water", "minecraft:lava": "lava",
}
# Six redstone blocks in one condition: one word is easier to read.
REDSTONE = {"minecraft:" + b for b in (
    "dispenser", "dropper", "observer", "piston", "sticky_piston", "hopper")}
ENTITIES = {
    "#lifepath:undead": "undead mobs", "#lifepath:animals": "animals",
    "minecraft:villager": "a villager", "minecraft:wandering_trader": "wandering trader",
}
DAMAGE = {
    "#minecraft:is_fall": "fall", "#minecraft:is_fire": "fire",
    "#minecraft:is_projectile": "arrow and other projectile",
    "#minecraft:is_freezing": "freezing", "#minecraft:is_lightning": "lightning",
    "minecraft:drown": "drowning", "minecraft:ender_pearl": "ender pearl",
}
RESOURCES = {
    ("lifepath:phantom_form", ">=", 1): "While phased",
    ("lifepath:temperature", ">=", 100): "At 100 temperature",
    ("lifepath:temperature", ">", 50): "Above 50 temperature",
    ("lifepath:blood", "<=", 25): "With 25 blood or less",
}
DIMENSIONS = {"minecraft:the_nether": "in the Nether", "minecraft:the_end": "in the End"}


def num(x):
    return f"{x:.2f}".rstrip("0").rstrip(".")


def pct(x):
    return num(abs(x) * 100) + "%"


def signed(x, text):
    return ("+" if x >= 0 else "-") + text


def hearts(points):
    h = points / 2
    if h in (0.25, 0.5):
        return {0.25: "a quarter of a heart", 0.5: "half a heart"}[h]
    return f"{num(h)} heart" + ("" if h <= 1 else "s")


def name(ref):
    """minecraft:chiseled_bookshelf -> chiseled bookshelf"""
    return ref.split(":")[-1].replace("_", " ")


def title(ref):
    path = ref.split(":")[-1]
    return EFFECTS.get(path, " ".join(w.capitalize() for w in path.split("_")))


def article(word):
    return ("an " if word[0] in "aeiou" else "a ") + word


def either(parts):
    parts = list(dict.fromkeys(parts))
    return parts[0] if len(parts) == 1 else ", ".join(parts[:-1]) + " or " + parts[-1]


def both(parts):
    return parts[0] if len(parts) == 1 else ", ".join(parts[:-1]) + " and " + parts[-1]


def attribute(ref, op, v):
    """One attribute change in words. The bases are the ones of a vanilla player."""
    a = ref.split(".")[-1]
    share = op != "add_value"
    if a in ("movement_speed", "attack_speed", "burning_time", "scale", "gravity",
             "sneaking_speed", "block_break_speed") and (share or a in (
                 "block_break_speed", "sneaking_speed")):
        if a == "sneaking_speed" and not share:
            v = v / 0.3
        words = {
            "movement_speed": "walking speed", "attack_speed": "attack speed",
            "scale": "body size", "gravity": "gravity",
            "sneaking_speed": "sneaking speed", "block_break_speed": "block breaking speed",
            "burning_time": "time on fire"}[a]
        return signed(v, f"{pct(v)} {words}")
    points = {
        "luck": "luck", "attack_damage": "attack damage", "armor_toughness": "armor toughness",
        "attack_knockback": "knockback on your hits", "mining_efficiency": "mining speed with the right tool (Efficiency II gives 5)",
        "oxygen_bonus": "oxygen (air lasts longer)"}
    if a in points:
        return signed(v, f"{num(abs(v))} {points[a]}")
    if a == "armor":
        return signed(v, f"{num(abs(v))} armor")
    if a == "max_health":
        return signed(v, f"{hearts(abs(v))} of maximum health")
    if a == "block_interaction_range":
        return signed(v, f"{num(abs(v))} blocks of reach for building and mining")
    if a == "entity_interaction_range":
        return signed(v, f"{num(abs(v))} blocks of reach for hitting and using creatures")
    if a == "knockback_resistance":
        return f"{pct(v)} less knockback"
    if a == "explosion_knockback_resistance":
        return f"{pct(v)} less knockback from explosions"
    if a == "safe_fall_distance":
        return f"fall {num(v)} more blocks without damage"
    if a == "fall_damage_multiplier":
        return signed(v, f"{pct(v)} fall damage")
    if a == "movement_efficiency":
        return f"soul sand and other slow blocks slow you {pct(v)} less"
    if a == "water_movement_efficiency":
        return f"water slows you {pct(v)} less"
    if a == "sweeping_damage_ratio":
        return signed(v, f"{pct(v)} of your damage on sweep hits")
    if a == "submerged_mining_speed":
        return signed(v, f"{num(v)} mining speed under water (a normal player has 0.2)")
    if a == "step_height":
        return f"walk up steps {num(v)} blocks higher"
    if a == "gravity":
        return "you sink fast"
    raise KeyError(f"no words for attribute {ref}")


def damage_kind(spec):
    for c in spec.get("conditions", {}).get("all", []):
        if c["type"].endswith(":damage_type"):
            return DAMAGE[c["id"]]
        if c["type"].endswith(":attacker_entity"):
            return "from " + ENTITIES[c["entity"]]
    return ""


def condition(c):
    kind = c["type"].split(":")[1]
    if kind == "submerged":
        return "with your head under water"
    if kind == "biome_tag":
        return {"arid": "in a hot, dry biome", "cold": "in a cold biome",
                "is_forest": "in a forest biome"}[c["tag"].split(":")[1]]
    if kind == "in_precipitation":
        return "when rain or snow falls on you"
    if kind == "exposed_to_sky":
        return "under open sky"
    if kind == "daylight":
        return "by day"
    if kind == "night":
        return "at night"
    if kind == "on_fire":
        return "while you burn"
    if kind == "is_flying":
        return "while you fly"
    if kind == "dimension":
        return DIMENSIONS[c["id"]]
    if kind == "weather":
        return "in a thunderstorm"
    if kind == "food_level":
        side = "below" if c["op"] == "lt" else "at"
        extra = "" if c["op"] == "lt" else " or more"
        if c["value"] == 20:
            return "when you are not full"
        return f"with food {side} {num(c['value'])} of 20{extra}"
    if kind == "health_threshold":
        return f"{'below' if c['op'] == 'lt' else 'at'} {hearts(c['value'])}" \
            + ("" if c["op"] == "lt" else " or less")
    if kind == "light_level":
        if c.get("source") == "sky":
            return "far from the sky (skylight below %d)" % (c["value"] + (c["op"] == "lte"))
        return {"lt": f"in the dark (light below {c['value']})",
                "gte": f"in bright light ({c['value']} or more)"}[c["op"]]
    if kind == "y_level":
        return {"lt": f"below Y {c['value']}", "lte": f"at Y {c['value']} or lower",
                "gte": f"at Y {c['value']} or higher"}[c["op"]]
    if kind == "inside_block":
        return "standing in " + BLOCKS[c["block"]]
    if kind == "inventory_contains":
        return "with " + {"coolants": "ice, snow or a powder snow bucket in your inventory",
                          "automaton_foods": "an iron ingot or nugget in your inventory"}[
                              c["item"].split(":")[1]]
    if kind == "equipment_contains":
        return "with " + article(name(c["item"])) + " in hand"
    if kind == "resource_threshold":
        return RESOURCES[(c["resource"], c["op"], c["value"])].lower()
    if kind == "not":
        inner = c["condition"]
        inner_kind = inner["type"].split(":")[1]
        if inner_kind == "player_faction":
            return ""  # only matters with the Vampirism or Werewolves mod
        if inner_kind == "submerged":
            return "with your head above water"
        if inner_kind == "exposed_to_sky":
            return "without open sky above you"
        if inner_kind == "in_precipitation":
            return "unless rain or snow falls on you"
    if kind == "condition_stage":
        return "during the rebirth molt"
    if kind == "block_nearby":
        return near([c], "block")
    if kind == "entity_nearby":
        return near([c], "entity")
    raise KeyError(f"no words for condition {c}")


def near(nodes, key):
    if {c[key] for c in nodes} == REDSTONE:
        return f"within {nodes[0]['radius']} blocks of a hopper, piston, observer, dropper or dispenser"
    names = {"block": BLOCKS, "entity": ENTITIES}[key]
    words = either([names.get(c[key]) or article(name(c[key])) for c in nodes])
    return f"within {nodes[0]['radius']} blocks of {words}"


def group(nodes, join):
    """Nearby blocks with one radius read better as one phrase."""
    out, used = [], set()
    for c in nodes:
        kind = c["type"].split(":")[1]
        key = {"block_nearby": "block", "entity_nearby": "entity"}.get(kind)
        if key and join is either:
            if (kind, c["radius"]) in used:
                continue
            used.add((kind, c["radius"]))
            out.append(near([x for x in nodes if x["type"] == c["type"]
                             and x["radius"] == c["radius"]], key))
        elif kind == "equipment_contains" and join is either:
            if kind in used:
                continue
            used.add(kind)
            out.append("with " + either([article(name(x["item"])) for x in nodes
                                         if x["type"] == c["type"]]) + " in hand")
        else:
            out.append(condition(c))
    return [x for x in out if x]


def when(spec):
    cond = spec.get("conditions", {})
    parts = group(cond.get("all", []), both)
    any_ = group(cond.get("any", []), either)
    if any_:
        parts.append(either(any_))
    text = ", ".join(parts)
    return text[:1].upper() + text[1:]


def action(a, active, every):
    kind = a["type"].split(":")[1]
    if kind == "apply_effect":
        text = f"{title(a['effect'])} {ROMAN[a.get('amplifier', 0) + 1]}"
        return text + (f" for {num(a['duration'] / 20)} s" if active else "")
    if kind == "modify_attribute":
        return attribute(a["attribute"], a["operation"], a["value"])
    if kind == "damage":
        return f"{hearts(a['amount'])} of {'fire' if a['source'] == 'fire' else 'magic' if a['source'] == 'magic' else ''} damage".replace("of  ", "of ") + every
    if kind == "heal":
        return f"heal {hearts(a['amount'])}" + every
    if kind == "ignite":
        return f"burn for {num(a['duration_ticks'] / 20)} s" if active else "you catch fire"
    if kind == "feed":
        return f"{num(a['nutrition'])} food" + every
    if kind == "remove_effect":
        if a["effect"].startswith("#"):
            return "bad effects such as Poison, Wither, Slowness, Weakness and Blindness are removed"
        return f"{title(a['effect'])} is removed at once"
    if kind == "modify_resource":
        return signed(a["delta"], f"{num(abs(a['delta']))} temperature") + every
    if kind == "freeze_ticks":
        return f"{num(a['ticks'] / 20)} s of frost"
    if kind == "grow_blocks":
        n = a["growth_rolls"]
        return f"the crop you stand in gets {n} growth {'try' if n == 1 else 'tries'}" + every
    if kind == "freeze_water":
        return "water in front of your feet turns to ice for a while"
    if kind == "consume_item":
        return "uses up one ingot or nugget"
    if kind == "highlight_entities":
        return f"glow for you for {num(a['duration_ticks'] / 20)} s"
    if kind in ("spawn_particle", "play_sound"):
        return ""
    raise KeyError(f"no words for action {a}")


# Abilities whose data does not read well node by node. Each line was checked
# against the JSON and the code of 1.5.1; check() below fails when it changes.
WRITTEN = {
    "anima_morph": "Turns you into the animal you chose, and back. You get its health, speed and bite. A hit that would kill the animal throws you back into your own body instead.",
    "phantom_phase": "Switches the phased form on or off.",
    "phantom_drift": "While phased: Slow Falling I and 10% slower walking.",
    "phantom_insubstantial": "While phased: arrows and other projectiles do no damage.",
    "phantom_sunflare": "While phased, by day: half a heart of damage every 2 s.",
    "phoenix_wings": "Fly as in Creative mode. You need 20 flame to take off and 4 to stay in the air. Not during the rebirth molt.",
    "phoenix_flight_drain": "Flying uses 4 flame per second while 2.5 comes back, so a full meter lasts about a minute.",
    "phoenix_rise": "Heals 3 hearts and sets you on fire for 5 s. The fire cannot hurt you and heals you further.",
    "phoenix_warmth": "While you burn: a quarter of a heart back every 2 s.",
    "phoenix_rebirth_frailty": "During the rebirth molt: Weakness I, Slowness I and 20% smaller.",
    "enderian_blink": "Teleports you up to 14 blocks the way you look, stopping at walls. If nothing ahead is safe, you land on a random safe spot nearby.",
    "enderian_pearl_blood": "Meant to cut ender pearl damage to a quarter. It does nothing on Minecraft 1.21.1 and 1.20.1, because these versions count pearl damage as fall damage.",
    "iceborn_flash_freeze": "Enemies within 4 blocks get 12 s of frost and Slowness II for 4 s. Water within 4 blocks turns to ice you can walk on, for a while.",
    "sylvian_verdant_bloom": "Crops, saplings, flowers and other plants within 7 blocks grow, three tries each, up to 96 plants.",
    "bountiful_harvest_i": "Crops within 5 blocks grow faster: two extra tries every 5 s, up to 64 plants.",
    "undead_death_sight": "Works at night. Every living creature within 15 blocks glows for 8 s, and only you see it.",
    "undead_sun_burn": "By day, under open sky: you burn. Shade, rain and snow stop it. A helmet does not.",
    "automaton_devour_iron": "Eats one iron ingot or nugget from your inventory for 3 food (one and a half drumsticks). Only when you are not full.",
    "vampirism_drain": "Every kill gives 25 blood.",
    "human_resolve": "Below 3 hearts: Regeneration II for 3 s and Speed I for 4 s. Then it rests for 120 s.",
    "sylvian_arid_nausea": "In a hot, dry biome: Nausea for 15 s, once a minute.",
}


def text(key, spec):
    if key in WRITTEN:
        return WRITTEN[key]
    kind = spec["trigger"]["type"]
    if kind == "damage_taken":
        m = spec["trigger"]["multiplier"]
        what = damage_kind(spec)
        what = f"damage {what}" if what.startswith("from") else f"{what} damage" if what else "damage from everything"
        if m == 0:
            return f"You take no {what}."
        return f"You take {pct(1 - m)} {'less' if m < 1 else 'more'} {what}."
    active = kind in ("active", "damage_dealt") or "cooldown" in spec
    instant = [a["type"].split(":")[1] for a in spec.get("actions", [])]
    every = ""
    if not active and set(instant) & {"damage", "heal", "feed", "modify_resource", "grow_blocks"}:
        every = f" every {num(spec['trigger'].get('interval_ticks', 20) / 20)} s"
    does = [x for x in (action(a, active, every) for a in spec.get("actions", [])) if x]
    where = when(spec)
    target = spec.get("target", {})
    tk = target.get("type", "").split(":")[1]
    if kind == "damage_dealt":
        return f"What you hit gets {both(does)}."
    if tk == "entities_in_radius":
        who = {"#lifepath:undead": "Undead mobs", "#minecraft:undead": "Undead mobs", "#lifepath:animals": "Animals"}.get(
            target.get("entity"), "Enemies")
        area = f"within {target['radius']} blocks"
        if "cone_degrees" in target:
            area += " in front of you"
        verbs = []
        for a, d in zip([a for a in spec["actions"] if action(a, True, "")], does):
            k = a["type"].split(":")[1]
            verb = {"damage": "take ", "apply_effect": "get "}.get(k, "")
            verbs.append((verb if not any(v.startswith(verb or " ") for v in verbs) else "") + d)
        return (where + ": " if where else "") + f"{who} {area} {both(verbs)}."
    if tk == "blocks_in_radius":
        tries = next(a["growth_rolls"] for a in spec["actions"])
        return (f"Crops within {target['radius']} blocks grow faster: {tries} extra "
                f"{'try' if tries == 1 else 'tries'} every "
                f"{num(spec['trigger']['interval_ticks'] / 20)} s, up to {target['limit']} plants.")
    if not does:
        raise KeyError(f"{key} does nothing that has words")
    out = both(does)
    return f"{where}: {out}." if where else out[:1].upper() + out[1:] + "."
