import sys; sys.path[:0]=['/tmp/promo/lib','/tmp/promo/lifepath']
from render import *; from brand import BRAND
R='/home/user/lifepath/docs/promo/capture/raw/'
F=lambda *a,**k: feature_card(BRAND,*a,**k)
HERO=R+'lp_07_dragonborn_breath.png'
BIG=" .bt{font-size:46px} .bd{font-size:32px;margin-top:14px}"
def boxes(items,cols=2,rows=2):
    b="".join(f'<div class="box"><div class="bt">{a}</div><div class="bd">{c}</div></div>' for a,c in items)
    return f'<div class="grid" style="grid-template-columns:repeat({cols},1fr);grid-template-rows:repeat({rows},1fr)">{b}</div>'

decay=info_card(BRAND,"Mastery you keep by using it","Decay that respects your time",
  boxes([("Levels 0 to 25 never fade","The basics are yours for good. Decay only touches real mastery."),
         ("48 hours of grace","A skill starts to slip only after two real-world days without use."),
         ("Your trade is protected","Your specialization's skills have a floor they can never fall below."),
         ("Level 100 banks XP","Surplus XP at the cap absorbs decay before the level drops.")]),BIG)

econ=info_card(BRAND,"For multiplayer packs","Players specialize, so players trade",
  boxes([("Skill gates, not walls","Ore tiers, weapons, armor, bows and tools unlock every 10 levels. Under-levelled ores mine slowly; under-levelled weapons hit like fists."),
         ("No one-man army","A breadth tax speeds up decay for every high off-trade skill you hold. Generalists pay half."),
         ("Quality crafting","Skill sets failure chance, output and quality tiers, and experts sign their work, through mods like Overgeared and Kaleidoscope Cookery."),
         ("Milestones every 10 levels","All 20 skills grant a signature perk at each milestone, on top of attribute bonuses.")]),BIG)

compat=info_card(BRAND,"Drops into big packs","Hooks into the mods you already run",
  '<div class="box" style="height:100%;display:flex;flex-direction:column;justify-content:center"><div class="bd" style="font-size:44px;line-height:1.7;color:var(--fg)">'
  'Create · Create&nbsp;Horsepower · Steam&nbsp;&#39;n&#39;&nbsp;Rails · Farmer&#39;s&nbsp;Delight · Farmer&#39;s&nbsp;Respite · Kaleidoscope&nbsp;Cookery · Brewin&#39;&nbsp;and&nbsp;Chewin&#39; · Butchery · Overgeared · TimberTales · First&nbsp;Aid · Icy&#39;s&nbsp;Better&nbsp;Horses · Naturalist · Hexalia · Vinery · Chipped · Map&nbsp;Atlases · Immersive&nbsp;Melodies · Cook&#39;s&nbsp;Collection · Romanian&nbsp;Delight · Woodworks and more'
  '</div><div class="bd" style="margin-top:40px;font-size:32px">37 optional integrations on NeoForge, each active only when its mod is installed. Everything else is data: species, skills, abilities, gates and XP sources are datapack JSON.</div></div>')

cards=[
 ('01-title',title_card(BRAND,HERO)),
 ('02-species',F(R+'lp_01_species_picker.png',"15 species, 15 ways to play","Click a card to see exactly what it gives and what it costs. Dragonborn: fire can't hurt you, but deep cold bites twice as deep.",zoom=1.15,focus="50% 30%")),
 ('03-species2',F(R+'lp_02_species_picker_scrolled.png',"Goliath, Iceborn, Sylvian, Undead and more","Every species has its own strengths, weaknesses and abilities. Some are hidden until unlocked.",zoom=1.15,focus="50% 30%")),
 ('04-spec',F(R+'lp_03_spec_picker.png',"17 specializations: a head start, not a lock","A trade makes its skills grow faster and protects them from decay. Anyone can still learn anything.",zoom=1.15,focus="50% 30%")),
 ('05-character',F(R+'lp_04_character_screen.png',"Your character at a glance","Species, trade, conditions, attunements, traits and every ability you own, with the active one on a key.",zoom=1.15,focus="88% 25%")),
 ('06-skills',F(R+'lp_05_skills_screen.png',"20 skills that level by doing","Mine to raise Mining, cook to raise Cooking. From Archery to Woodcutting, including Music, Diagnosis and Treatment.",zoom=1.3,focus="45% 45%")),
 ('07-detail',F(R+'lp_06_skill_detail_roadmap.png',"Every level means something","Each skill shows its roadmap: a named milestone every 10 levels, what you get now, and how to improve.",zoom=1.25,focus="50% 40%")),
 ('08-phoenix',F(R+'lp_08_phoenix_rise.png',"Phoenix: burn and rise again","Phoenix players take flight, set the air on fire and come back from death, at a price.")),
 ('09-iceborn',F(R+'lp_10_iceborn_flash_freeze.png',"Iceborn: Flash Freeze","Freeze the mobs around you. Iceborn manage a body temperature that heat and cold push around.")),
 ('10-anima',F(R+'lp_11_anima_morph.png',"Anima: become the animal","Shift into a wolf, fox, cat, rabbit, goat, panda, polar bear or sheep, with that animal's health, speed and bite.")),
 ('11-goliath',F(R+'lp_12_goliath.png',"Goliath: built bigger","A larger frame, harder hits, a war cry and thunderous steps. Also a bigger target.")),
 ('12-sylvian',F(R+'lp_14_sylvian_bloom.png',"Sylvian: Verdant Bloom","Forest folk make the ground flower around them and grow stronger among trees.")),
 ('13-gate',F(R+'lp_17_gate_armor.png',"Gear you have to earn","Diamond armor needs Defence 50. Gates are clear about what unlocks them and never lock you out of doors or chests.",focus="center 75%")),
 ('14-vampire',F(R+'lp_20_conditions.png',"Vampirism and lycanthropy","Conditions bring their own resource bars, powers and weaknesses: a vampire feeds on blood and sickens in the sun.",zoom=1.15,focus="50% 30%")),
 ('15-decay',decay),
 ('16-economy',econ),
 ('17-compat',compat),
]
O2='/tmp/promo/lifepath/gallery/'
import shutil; shutil.rmtree(O2,ignore_errors=True)
J=[(*c,O2+f'gallery-{k}.png') for k,c in cards]
B2=dict(BRAND,tagline='Become what you practice. 15 species, 17 trades, 20 skills.',chips=["NeoForge + Fabric 1.21.1","Forge + Fabric 1.20.1","Datapack driven"])
J.append((*header_banner(B2,HERO),O2+'banner.png'))
render_all(J)
from PIL import Image
import os
for f in sorted(os.listdir(O2)):
    p=O2+f
    if f.startswith('gallery') and f.endswith('.png') and os.path.getsize(p)>1_400_000:
        Image.open(p).convert('RGB').save(p[:-4]+'.jpg',quality=92); os.remove(p)
