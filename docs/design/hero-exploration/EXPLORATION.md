> Archived phase 1 comparison. The owner subsequently selected B; see README.md and selected-b.html for the current review. Statements below describe the earlier phase only.

# 홈 관계도 디자인 탐색 — 선택 전

2026-12-09. Phase 1 discussion artifact, **not approved and not a product implementation**. No deployment or PR opened. Existing `docs/DESIGN.md` remains authoritative until a direction is selected.

## View the actual designs

Run from the repository root: `python -m http.server 4178 --bind 127.0.0.1 --directory docs/design/hero-exploration`.

- [A · 이름으로 읽기](http://127.0.0.1:4178/a.html) — recommended starting point
- [B · 얼굴로 기억하기](http://127.0.0.1:4178/b.html)
- [C · 관계로 읽기](http://127.0.0.1:4178/c.html)

These are working local browser routes, not deployed public URLs. A kept-open Orca terminal serves them for discussion on this computer. Each page links all proposals and has a light/dark toggle; resizing shows the mobile treatment. HTML also opens directly from disk. The search and account are inert context illustrations. No API calls, dependencies, external fonts, images or analytics are loaded.

| Direction | Desktop | Mobile | Tradeoff |
|---|---|---|---|
| A · Name-led map | Five first-letter cards around a strongly outlined protagonist; four labeled curves | One legible relationship sentence instead of shrinking a graph | Best relationship comprehension and lowest maintenance; less character personality |
| B · Monochrome portraits | Same spatial model with five original grayscale SVG busts | Same concise sentence as A | Helps visual recognition if portraits are distinctive; requires art consistency and editorial ownership |
| C · Relationship editorial | Protagonist header and four numbered relationship rows | Same full list at readable size | Clearest directions at narrow widths; less immediately recognizable as a graph-making tool |

Recommendation: **A**, keeping the existing graph identity and concentrating on names, arrow direction and whitespace. Choose B only if character recognition/atmosphere matters enough to maintain a consistent original illustration set. C is a meaningful alternate information structure, not just a new skin, and needs an explicit exception to the current shared graph-component policy.

## Rendered examples

| | Desktop | Mobile |
|---|---|---|
| A | [PNG](previews/a-desktop.png) | [PNG](previews/a-mobile.png) |
| B | [PNG](previews/b-desktop.png) | [PNG](previews/b-mobile.png) |
| C | [PNG](previews/c-desktop.png) | [PNG](previews/c-mobile.png) |

[Current deployed desktop reference](previews/current-desktop.png). [B dark-mode check](previews/b-dark-desktop.png). All proposal previews are actual Orca browser renders, not generated conceptual pictures. Desktop 1440×1000; narrow viewport 390×1100. Tall full-page mobile captures repeated content in the Orca capture engine, so the committed mobile PNGs use bounded viewport captures. PNGs can also be opened through `/previews/a-desktop.png` etc on the running preview server.

## Evidence and constraints

- Inspected deployed `https://54-117-82-118.sslip.io/` in Orca at desktop and narrow width, and read `HeroMap.tsx`, `home.css`, `docs/DESIGN.md`, and the existing design README.
- Existing map is a 560×400 decorative, `aria-hidden` composition with shared person/edge components. It is hidden at ≤640px. Header, search copy, grid and yellow ribbon are retained as surrounding context; this is not a full-site redesign.
- Current source uses **스승**, public solid line, for 백무현 → 이서하. Task reference requests **비밀 스승**. Explorations deliberately show the requested wording with a dashed line. Confirm the content before finalizing; no product data was changed.
- 레아 ↔ 이서하 stays bidirectional. 카엘 → 이서하 and 마르센 공작 → 이서하 stay one-way. 백무현 keeps a readable 사망 badge; death does not automatically mean the relationship ended.
- Relationship text stays neutral; only lines/dots/borders carry relationship color. Secret relationships use dashed strokes or underlines and explicit 비밀 wording. Affiliations/status are neutral. Yellow remains outside character cards and relationships.
- A/B mobile sentence proposes a small change from currently hiding the decoration entirely. C proposes full mobile relationships. Both choices require discussion; do not treat them as an approved change to §14.
- Portraits and first-letter identity are proposed alternatives to the existing image-placeholder icon, not changes to the editor or other users' maps. Existing policy for other users' photos still applies.
- System Korean fonts keep these examples self-contained. Product typography remains governed by the existing two font variables; the original live site uses Gowun Batang/Noto Sans KR. Final selected renders should use the approved product font stack.

## Do images help?

Faces can help recognize a person across repeated appearances, but cannot explain who loves or opposes whom. The arrow and Korean label do that work. At a 40–52px thumbnail, elaborate outfits, backgrounds and painterly detail become noise. Recommend either no image (A) or a coordinated, tightly cropped, monochrome head-and-shoulders set (B), with distinct silhouettes and identical lighting/crop. No raster image generation is necessary for this phase.

The five B portraits are original code-native SVG geometry authored for this exploration in `build.py`; they are not taken from a comic, celebrity, commercial character sheet or another artist. They are exploratory icons, not approved canon designs. No external character-art rights are assumed. Before production, assign an owner and record the actual commissioning/licensing terms if new artwork replaces these shapes. Never label a sourced image as owned simply because it is downloaded or AI generated.

## Proposed asset maintenance plan (pending selection)

1. **Owner:** name one design owner for visual consistency and one content owner for identity, affiliation, relationship direction and story snapshot. A frontend maintainer reviews size, fallback and accessibility. These are roles to assign, not people already appointed.
2. **Source/provenance:** keep an asset manifest with stable character ID, display name, creator, creation/source date, source URL or source file, rights basis/permission evidence, allowed uses, edits/crop, reviewer, and version. For generated artwork also record tool/model, prompt/reference provenance and generation date. Keep private contracts outside the public repo and link their internal record ID.
3. **Storage/naming:** proposed production directory `frontend/public/hero/characters/`; use stable ASCII IDs such as `seoha-portrait-v1.svg` or `seoha-portrait-v1-96.webp`, never Korean display names or mutable array positions as asset keys. Keep editable originals and manifest in `docs/design/hero-assets/`. These paths are proposals, not existing infrastructure. No public upload feature is needed for this fixed marketing example.
4. **Optimization:** prefer optimized SVG for these simple portraits (strip editor metadata/scripts; constrain viewBox). If raster art is selected, deliver 96px and 144px WebP/AVIF with a tested fallback, sRGB, explicit dimensions and focal point; proposed budget ≤12KB per 96px portrait and ≤60KB for five. Measure rather than assume the budget is met. Keep full-resolution masters out of the shipped directory.
5. **Fallback:** deterministic first Korean character on a neutral tile, plus full visible name. Missing/failed/removed image must retain the tile dimensions and name; no broken-image icon, layout jump, random avatar, or unrelated replacement. Do not encode affiliation in image color. Adjacent portraits are decorative (`alt=""`) when the name is already present.
6. **Replacement:** edit manifest mapping by stable ID, add a new versioned filename, preserve the previous source for review, verify all five cards in both modes, then replace the manifest reference. Cache invalidation follows the changed version/hash. If rights expire, remove the shipped reference immediately and use the first-letter fallback; preserve only the permitted audit metadata.
7. **Update trigger:** review whenever sample cast, story snapshot or design tokens change; review provenance at each artwork replacement. No routine regeneration or CMS is needed for five static demonstration characters. Keep screenshot fixtures paired with the selected sample data so names and arrows cannot drift silently.
8. **Review checklist:** all four directions and labels correct; no card/label overlap at 560×400; 390px and 320px overflow check; light/dark contrast; 44px real control targets; keyboard focus; no motion dependency; failed-image behavior; no external network request; no changes to signup/realtime. Existing graph remains decorative unless an accessible textual equivalent and interaction requirements are deliberately introduced.

## Decisions for discussion

1. Choose **A name-led**, **B portraits**, or **C relationship list**. Recommendation A; B is viable if visual character identity is a priority.
2. On mobile, keep the current hidden map, show A/B's compact example sentence, or show C's full relationship list? Recommendation compact sentence for A/B, without scaling the graph down.
3. Should 백무현's relation remain the live **스승** or become the requested **비밀 스승**, and who owns the sample cast/art approvals? Confirm before calling any screenshot final.

## Next phase

After the choice: refine the selected desktop/mobile/light/dark examples, record agreed decisions and explicitly update any conflicting design rules, finalize the asset manifest if needed, then prepare the requested repository PR with plan **and** final visual artifacts. Watch that PR's checks/reviews and address feedback; do not merge. No design choice is inferred from this exploration.

## Reusable sources

`build.py` generates `a.html`, `b.html`, `c.html`, `index.html`, and `styles.css` using only Python's standard library. All HTML/CSS/SVG is local and editable. Rebuild with `python docs/design/hero-exploration/build.py`; recapture PNGs after changing sources. This generator is design tooling only, not a proposed product rendering implementation.
