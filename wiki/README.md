# The Lifepath wiki

Published at <https://durdeuvlad.github.io/lifepath/>. A push to `main` that touches the wiki, or a new
release, builds and publishes it (`.github/workflows/wiki.yml`). A pull request only builds it.

## Build it on your computer

```
pip install -r wiki/requirements.txt
cd wiki
mkdocs serve
```

Then open <http://127.0.0.1:8000/lifepath/>. You need the git tags: `git fetch --tags`.

The build stops on a dead link, a missing picture, a heading that does not exist, or an em dash.

## Where things are

| Path | What it is |
|---|---|
| `docs/` | the pages people wrote |
| `content/species/`, `content/skills.yml`, `content/xp_names.yml` | the written half of the species and skill pages |
| `lifepath_data.py`, `facts.py` | the other half: reads the game data and turns it into sentences and tables |
| `content/icons/` | icons that only the wiki has. `draw.py` draws them |
| `content/pictures/` | pictures made in Blender, for ideas a screenshot cannot show. Real menus are real screenshots |
| `brand/` | colours, fonts, the looks of the front page and the species pages |
| `templates/` | front page, species page, skill page |
| `shell/` | search, menu, page layout, checks. Knows nothing about Lifepath |

## It describes the released version

Numbers come from the newest `vX.Y.Z` tag, not from the working tree. So a change to an ability shows up
when it is released, and never earlier. To see how the next version will look: `WIKI_REF=HEAD mkdocs serve`.

A few abilities have a hand-written text (`WRITTEN` in `facts.py`). When the data under one of them
changes, the build stops and names it. Correct the text, then build once with `WIKI_ACCEPT=1`.

Hand-written pages say "In version 1.5.1" where a fact ends with the next release. Search for that at
every release.

## The logo

There is one: `common/src/main/resources/assets/lifepath/icon.png`, the icon of the mod. Replace it
there and the wiki uses the new one, in the top bar and in the browser tab. Nothing else in the look
depends on it.

## A wiki for another mod

1. Copy `shell/`, `requirements.txt`, `.gitignore` and the workflow as they are.
2. Write a new `mkdocs.yml`: name, address, `extra.brand` and the menu.
3. Write a new `brand/brand.css`. It must define the colours in `:root`, the three fonts and the two
   frame shapes `--cut` and `--cut-small`. Everything else in it belongs to Lifepath.
4. Write `<mod>_data.py` with a class `Wiki(root)`: `version`, `pages()`, `files()` (at least
   `logo.png`), `nav(name)`, `nav_icon(url)`, and a method `m_name` for every `{{ name() }}` the pages use.
5. Write `templates/home.html`. The front page should show what that mod is about.

## At every release: the version history

`/history/` shows players what each version has, what came later and what is broken in it. It is made from
`versions.txt`; how to write an entry stands at the top of that file.

1. Write the entry of the new version from its release notes, one per version number, and leave the date empty. It stays
   hidden until the tag exists. A tag without an entry only gets a link to its release notes, and the build says so.
2. If a version is only for one Minecraft version, or a line only true there, start the line with `[1.20.1]`.
3. Go through the `?` lines at the top: a problem that is fixed now becomes a `!` line of the new version, one that was
   found becomes a new `?` line.
