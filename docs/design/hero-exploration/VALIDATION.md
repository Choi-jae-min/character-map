# Selected B validation — 2026-12-09

## Reproducible checks

```sh
python docs/design/hero-exploration/refine.py
python docs/design/hero-exploration/verify.py
git diff --check
```

`refine.py` regenerates HTML, source SVG exports and manifest; screenshot capture is a separate browser step. `verify.py` checks unique IDs, all five files, recorded sizes, valid SVG/viewBox, no script/external references, all six selected PNG files, four mobile rows and contrast pairs.

Observed results:

- Five distinct SVG files, **2014 bytes total** (397–418 bytes each); all manifest entries resolve.
- Light minimum neutral text contrast **6.14:1** and relationship graphic contrast **4.85:1**, against both background and card.
- Dark minimum neutral text contrast **8.14:1** and relationship graphic contrast **4.39:1**, against both background and card. This is a targeted token check, not a claim of a complete WCAG audit.
- All six selected PNGs exist; four mobile relationship rows are present.

## Orca browser inspection

Opened the real deployed home as context in phase 1, then inspected the selected local review page in the Orca browser.

| Case | Evidence / result |
|---|---|
| 1440×1000 light | `selected-b-desktop-light.png`; five portraits, full names and four labeled arrows visible |
| 1440×1000 dark | `selected-b-desktop-dark.png`; mode-specific relationship tokens and readable neutral labels |
| 390×1100 light/dark | `selected-b-mobile-light.png`, `selected-b-mobile-dark.png`; all four relationships retained, no graph scaled into tiny text |
| 320×1100 dark | `selected-b-320-dark.png`; full names and relation text visible; DOM viewport width 320, client/scroll width both 305 (15px scrollbar), no horizontal overflow |
| Missing images at 320px | Clicked the real preview control; `selected-b-fallback.png` shows five first-letter tiles and unchanged full names/relations; DOM confirms missing state and four rows |
| Desktop label overlap | Inspected rendered card/label dimensions and pixels; four pill boxes do not intersect cards or each other |

Desktop card boxes (relative to 560×400 map): `(12,35,188,68)`, `(360,35,188,68)`, `(179,167,202,76)`, `(12,304,188,68)`, `(360,304,188,68)`. Label centers `(85,131)`, `(380,131)`, `(92,259)`, `(407,259)`; dimensions 90×29, 90×29, 72×29 and 59×29. The labels use a half-width/height transform around those centers. Arrows terminate at the central card edges; the lover relationship has arrowheads at both ends.

The tall full-page capture path in Orca repeated pixels in phase 1. Selected previews use bounded viewport screenshots instead, visually inspected after capture. The standalone HTML remains scrollable for the surrounding notes and page context.

## Scope limits

No application code or dependencies changed. No backend API, signup, realtime or deployment was exercised or altered. Product font integration, actual image-load error handling and integration with shared card/edge components belong to the later implementation PR. This artifact demonstrates fallback through a preview toggle and uses inline SVG, so it does not assert a real network-image failure test. Design direction B is selected; detailed layout/content approval remains with the owner.
