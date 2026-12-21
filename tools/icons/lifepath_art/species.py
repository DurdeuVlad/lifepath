"""Species portraits and morph heads for Lifepath (original pixel art)."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from px import S, RAMPS, hexrgb

BASE = [
    '................',
    '................',
    '....HHHHHHHH....',
    '...HHHHHHHHHH...',
    '...HFFFFFFFFH...',
    '...FFFFFFFFFF...',
    '...FWEFFFFWEF...',
    '...FFFFFFFFFF...',
    '...FFFFFFFFFF...',
    '...FFFFMMFFFF...',
    '...FFFFFFFFFF...',
    '....FFFFFFFF....',
    '......FFFF......',
    '...CCCCCCCCCC...',
    '..CCCCCCCCCCCC..',
    '................',
]

def face(skin, hair, cloth, eye='black', mouth=None, extra=None, rows=None, eyecol=None):
    s = S(); rows = rows or BASE
    key = {'H': hair, 'F': skin, 'C': cloth, 'W': skin, 'E': skin, 'M': skin}
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in key and key[c]: s.p(x, y, key[c])
            elif c not in '.' and c not in key: s.p(x, y, c_mat[c])
    if extra: extra(s)
    img = s.render(); px = img.load()
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c == 'W': px[x, y] = hexrgb(eyecol[1] if eyecol else RAMPS['snow'][4])
            if c == 'E': px[x, y] = hexrgb(eyecol[0] if eyecol else RAMPS['black'][1])
            if c == 'M': px[x, y] = hexrgb(RAMPS[mouth or skin][0])
    return img

c_mat = {}

def rowsub(base, changes):
    r = [list(x) for x in base]
    for (x, y), c in changes.items(): r[y][x] = c
    return [''.join(x) for x in r]

SP = {}
def sp(n): 
    def d(f): SP[n] = f; return f
    return d

@sp('human')
def _(): return face('skin', 'brown', 'stone')

@sp('dwarf')
def _():
    rows = list(BASE)
    rows[2] = '....IIIIIIII....'; rows[3] = '...IIIIIIIIII...'; rows[4] = '..IIIIIIIIIIII..'
    rows[8] = '...DDDFFFFDDD...'; rows[9] = '...DDDDDDDDDD...'; rows[10] = '...DDDDDDDDDD...'
    rows[11] = '....DDDDDDDD....'; rows[12] = '.....DDDDDD.....'; rows[13] = '...CCCDDDDCCC...'
    c_mat.update({'I': 'stone', 'D': 'rust'})
    return face('skin', 'stone', 'brown', rows=rows)

@sp('iceborn')
def _():
    rows = list(BASE)
    rows[0] = '...I..I..I..I...'; rows[1] = '...II.II.II.II..'; rows[2] = '...IIIIIIIIIII..'
    rows[3] = '...SSSSSSSSSS...'
    c_mat.update({'I': 'ice', 'S': 'snow'})
    return face('sky', 'snow', 'ice', rows=rows, eyecol=('#1f6fb0', '#dff6ff'))

@sp('sylvian')
def _():
    rows = list(BASE)
    rows[0] = '.A............A.'; rows[1] = '.AA.LLLLLLLL.AA.'; rows[2] = '..ALLLLLLLLLLA..'
    rows[3] = '...LLLLLLLLLL...'
    c_mat.update({'A': 'brown', 'L': 'verdant'})
    return face('bone', 'verdant', 'verdant', rows=rows, eyecol=('#2c5e3a', '#e8ffe0'))

@sp('amphibian')
def _():
    rows = [
        '................',
        '..WWW......WWW..',
        '.WEEEW....WEEEW.',
        '.WEEEFFFFFFEEEW.',
        '..FFFFFFFFFFFF..',
        '.FFFFFFFFFFFFFF.',
        'FFFFFFFFFFFFFFFF',
        'FFFFFFFFFFFFFFFF',
        'FMMMMMMMMMMMMMMF',
        '.FFFFFFFFFFFFFF.',
        '..FFFFFFFFFFFF..',
        '...CCCCCCCCCC...',
        '..CCCCCCCCCCCC..',
        '................',
        '................',
        '................',
    ]
    return face('verdant', 'verdant', 'water', rows=rows, eyecol=('#1b1c21', '#f0f4a0'))

@sp('anima')
def _():
    rows = list(BASE)
    rows[0] = '..H..........H..'; rows[1] = '..HH........HH..'; rows[2] = '..HHHHHHHHHHHH..'
    rows[9] = '...FFFF..FFFF...'; rows[10] = '...FFFNNNNFFF...'
    rows[9] = '...FFFFKKFFFF...'
    c_mat.update({'N': 'bone', 'K': 'black'})
    return face('amber', 'brown', 'brown', rows=rows, eyecol=('#1b1c21', '#ffe08a'))

@sp('automaton')
def _():
    rows = list(BASE)
    rows[6] = '...FGGGGGGGGF...'; rows[7] = '...FFFFFFFFFF...'
    rows[9] = '...FFRRRRRRFF...'
    c_mat.update({'G': 'cyan', 'R': 'dsteel'})
    return face('stone', 'brass', 'brass', rows=rows,
                extra=lambda s: [s.p(x, y, 'brass') for x, y in ((2, 6), (13, 6), (2, 7), (13, 7))])

@sp('celestial')
def _():
    rows = list(BASE)
    rows[0] = '...OOOOOOOOOO...'; rows[1] = '..O..........O..'
    rows[2] = '....HHHHHHHH....'
    c_mat.update({'O': 'amber'})
    return face('bone', 'snow', 'amber', rows=rows, eyecol=('#c8871e', '#fff8b0'))

@sp('dragonborn')
def _():
    rows = list(BASE)
    rows[0] = '.R............R.'; rows[1] = '.RR..........RR.'; rows[2] = '..RRHHHHHHHHRR..'
    rows[9] = '...FFMMMMMMFF...'
    c_mat.update({'R': 'bone'})
    return face('crimson', 'ember', 'crimson', rows=rows, eyecol=('#ffd166', '#f08b2c'))

@sp('enderian')
def _():
    rows = list(BASE)
    rows[6] = '...FWEEFFEEWF...'
    return face('black', 'void', 'void', rows=rows, eyecol=('#b994ee', '#7d4cc4'))

@sp('goliath')
def _():
    rows = [
        '................',
        '..HHHHHHHHHHHH..',
        '.HHHHHHHHHHHHHH.',
        '.FFFFFFFFFFFFFF.',
        '.FFFFFFFFFFFFFF.',
        '.FBBBBFFFFBBBBF.',
        '.FWEFFFFFFFFWEF.',
        '.FFFFFFFFFFFFFF.',
        '.FFFFFFFFFFFFFF.',
        '.FFFMMMMMMMMFFF.',
        '.FFFFFFFFFFFFFF.',
        '..FFFFFFFFFFFF..',
        '...FFFFFFFFFF...',
        'CCCCCCCCCCCCCCCC',
        'CCCCCCCCCCCCCCCC',
        '................',
    ]
    c_mat.update({'B': 'dsteel'})
    return face('stone', 'brass', 'brass', rows=rows)

@sp('hellborn')
def _():
    rows = list(BASE)
    rows[0] = '..K..FFFFFF..K..'.replace('F', 'L'); rows[1] = '..KK.LLLLLL.KK..'; rows[2] = '...KHHHHHHHHK...'
    c_mat.update({'K': 'black', 'L': 'ember'})
    return face('crimson', 'black', 'black', rows=rows, eyecol=('#ffd166', '#ff8a1e'))

@sp('phantom')
def _():
    rows = [
        '................',
        '.....FFFFFF.....',
        '...FFFFFFFFFF...',
        '..FFFFFFFFFFFF..',
        '..FFFFFFFFFFFF..',
        '.FFFEEFFFFEEFFF.',
        '.FFFEEFFFFEEFFF.',
        '.FFFFFFFFFFFFFF.',
        '.FFFFFFMMFFFFFF.',
        '.FFFFFFMMFFFFFF.',
        '.FFFFFFFFFFFFFF.',
        '.FFFFFFFFFFFFFF.',
        '.FF.FFF..FFF.FF.',
        '.F...F....F...F.',
        '................',
        '................',
    ]
    return face('sky', 'sky', 'sky', rows=rows, eyecol=('#24505c', '#24505c'))

@sp('phoenix')
def _():
    rows = [
        '....HH.HH.......',
        '...HHHHHH.......',
        '....FFFFFF......',
        '...FFFFFFFF.....',
        '..FFFFFFFFFF....',
        '..FFFWEFFFFF....',
        '..FFFFFFFFFBB...',
        '..FFFFFFFFFBBBB.',
        '..FFFFFFFFFBBB..',
        '..FFFFFFFFFB....',
        '...FFFFFFFF.....',
        '....FFFFFF......',
        '...CCCCCCCC.....',
        '..CCCCCCCCCC....',
        '.CCCCCCCCCCCC...',
        '................',
    ]
    c_mat.update({'B': 'amber'})
    return face('ember', 'amber', 'ember', rows=rows, eyecol=('#1b1c21', '#fff8b0'))

@sp('undead')
def _():
    rows = [
        '................',
        '....NNNNNNNN....',
        '...NNNNNNNNNN...',
        '..NNNNNNNRRRRN..',
        '..NNNNNNNRRRRN..',
        '..NNKKKNNKKKRN..',
        '..NNKKKNNKKKRN..',
        '..NNKKKNNKKKNN..',
        '...NNNNKKNNNN...',
        '....NNNNNNNN....',
        '....NKNKNKNN....',
        '....NNNNNNNN....',
        '...CCCCCCCCCC...',
        '..CCCCCCCCCCCC..',
        '................',
        '................',
    ]
    c_mat.update({'N': 'bone', 'R': 'rot', 'K': 'black'})
    return face('bone', 'bone', 'rot', rows=rows)

# ---- morph heads (animal faces, front view)
MO = {}
def mo(n):
    def d(f): MO[n] = f; return f
    return d

def head(rows, mats, eyes=((5, 7), (10, 7)), eyecol='#1b1c21', extra=None):
    s = S()
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c != '.': s.p(x, y, mats[c])
    if extra: extra(s)
    img = s.render(); px = img.load()
    for x, y in eyes: px[x, y] = hexrgb(eyecol)
    return img

CAT = [
    '................',
    '..A..........A..',
    '..AA........AA..',
    '..APA......APA..',
    '..AAAAAAAAAAAA..',
    '.AAAAAAAAAAAAAA.',
    '.AAAAAAAAAAAAAA.',
    '.AAAAAAAAAAAAAA.',
    '.AAAAAAAAAAAAAA.',
    '.AAAAAANNAAAAAA.',
    '..AAAAWWWWAAAA..',
    '...AAAWWWWAAA...',
    '....AAAAAAAA....',
    '................',
    '................',
    '................',
]
@mo('cat')
def _(): return head(CAT, {'A': 'amber', 'P': 'pinkish', 'N': 'pinkish', 'W': 'bone'}, eyecol='#3c8a3f')
@mo('fox')
def _():
    r = list(CAT); r[10] = '..AAWWWWWWWWAA..'; r[11] = '...WWWWWWWWWW...'; r[12] = '.....WWKKWW.....'; r[9] = '.AAAAAAAAAAAAAA.'
    return head(r, {'A': 'ember', 'P': 'black', 'N': 'black', 'W': 'bone', 'K': 'black'})
@mo('wolf')
def _():
    r = list(CAT); r[10] = '..AAWWWWWWWWAA..'; r[11] = '...AWWWWWWWWA...'; r[12] = '....AWWKKWWA....'; r[9] = '.AAAAAAAAAAAAAA.'
    return head(r, {'A': 'stone', 'P': 'dsteel', 'N': 'black', 'W': 'bone', 'K': 'black'}, eyecol='#c8871e')
@mo('rabbit')
def _():
    r = ['.....A....A.....', '....APA..APA....', '....APA..APA....', '....APA..APA....', '....AAA..AAA....',
         '...AAAAAAAAAA...', '..AAAAAAAAAAAA..', '..AAAAAAAAAAAA..', '..AAAAAAAAAAAA..', '..AAAAANNAAAAA..',
         '...AAAWWWWAAA...', '....AAWWWWAA....', '.....AAAAAA.....', '................', '................', '................']
    return head(r, {'A': 'brown', 'P': 'pinkish', 'N': 'pinkish', 'W': 'bone'}, eyes=((5, 7), (10, 7)))
@mo('sheep')
def _():
    r = ['................', '...WWWWWWWWWW...', '..WWWWWWWWWWWW..', '.WWWWWWWWWWWWWW.', 'EWWAAAAAAAAAAWWE',
         'EE.AAAAAAAAAA.EE', '...AAAAAAAAAA...', '...AAAAAAAAAA...', '...AAAAAAAAAA...', '...AAAAAAAAAA...',
         '....AAANNAAA....', '....AAAAAAAA....', '.....AAAAAA.....', '................', '................', '................']
    return head(r, {'A': 'bone', 'W': 'snow', 'N': 'pinkish', 'E': 'bone'}, eyes=((5, 7), (10, 7)))
@mo('goat')
def _():
    r = ['.H............H.', '.HH..........HH.', '..HH........HH..', '...HAAAAAAAAH...', '..AAAAAAAAAAAA..',
         'EEAAAAAAAAAAAAEE', '..AAAAAAAAAAAA..', '...AAAAAAAAAA...', '...AAAAAAAAAA...', '....AAAAAAAA....',
         '....AAANNAAA....', '.....AAAAAA.....', '......BBBB......', '.......BB.......', '................', '................']
    return head(r, {'A': 'snow', 'H': 'stone', 'N': 'pinkish', 'E': 'snow', 'B': 'bone'}, eyes=((5, 7), (10, 7)), eyecol='#c8871e')
@mo('panda')
def _():
    r = ['................', '.KKK........KKK.', '.KKKWWWWWWWWKKK.', '..KWWWWWWWWWWK..', '..WWWWWWWWWWWW..',
         '.WWWWWWWWWWWWWW.', '.WWKKKWWWWKKKWW.', '.WWKKKWWWWKKKWW.', '.WWWKKWWWWKKWWW.', '.WWWWWWKKWWWWWW.',
         '..WWWWWWWWWWWW..', '...WWWWWWWWWW...', '....WWWWWWWW....', '................', '................', '................']
    return head(r, {'W': 'snow', 'K': 'black'}, eyes=((4, 7), (11, 7)), eyecol='#ffffff')
@mo('polar_bear')
def _():
    r = ['................', '.WWW........WWW.', '.WWWWWWWWWWWWWW.', '..WWWWWWWWWWWW..', '.WWWWWWWWWWWWWW.',
         '.WWWWWWWWWWWWWW.', '.WWWWWWWWWWWWWW.', '.WWWWWWWWWWWWWW.', '.WWWWWNNNNWWWWW.', '..WWWNNKKNNWWW..',
         '..WWWNNNNNNWWW..', '...WWWNNNNWWW...', '....WWWWWWWW....', '................', '................', '................']
    return head(r, {'W': 'snow', 'N': 'bone', 'K': 'black'}, eyes=((5, 6), (10, 6)))

if __name__ == '__main__':
    here = os.path.dirname(os.path.abspath(__file__))
    gui = os.path.join(here, '..', '..', '..', 'common/src/main/resources/assets/lifepath/textures/gui')
    for n, f in SP.items(): f().save(os.path.join(gui, 'species', n + '.png'))
    for n, f in MO.items(): f().save(os.path.join(gui, 'morph', n + '.png'))
    print('wrote', len(SP), 'species and', len(MO), 'morph icons')
