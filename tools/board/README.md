# Sorting board tools

These scripts build the Golem Sorting Board (`board.template.html`), a page that puts every
survival item into a category, and generate the `groups:` section of `config.yml` from it.

## Inputs

These are not committed. Regenerate them when Minecraft updates.

- Item reports: `java -DbundlerMainClass=net.minecraft.data.Main -jar server.jar --reports --output <dir>/datagen/out`
- Item tags: unzip `data/minecraft/tags/item/*` from the vanilla server jar into `<dir>/tags` (so that `<dir>/tags/data/minecraft/tags/item/` exists)

## Files

- `classify.py <dir>`: the starting rules that sorted all survival items into themes. It also writes `<dir>/board/board.html`, the board page with the item list filled in.
- `board.template.html`: the board page. `classify.py` replaces `/*ITEMS*/[]` with the item list.
- `to_config.py <dir> <layout.json> <out.yml>`: turns the board's saved layout (the `board/layout` document in the
  board's database) into compact groups. It uses descriptive tags, name patterns and item
  names, and checks that every item lands in exactly one group.

## Group names

Group names are the sign labels players write. `to_config.py` reports a problem (and still
writes the file) if a name is too wide for one sign line (90 pixels, measured the way
`ChestReports.fitsOnSign` does). `NAMES` maps long board ids to short names.

In 3.1.0 the board's single "Concrete & terracotta" category was split in two (`concrete`,
`terracotta`) in `classify.py` and in `config.yml`. A board layout saved before then still
has the one category. Split it on the board before regenerating, or `to_config.py`
reports the long name.

The 3.2.0 clean-up of the default groups (`decorations`, `stone`, `utility-blocks` and
others) was made in `config.yml` by hand. `classify.py` and the board don't have it, so
groups regenerated from a board layout won't include it.
