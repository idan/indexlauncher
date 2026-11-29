---
id: 01M8MSZA8T91527X53AQB48CCX
anchor: '@file'
created: 2026-11-29T23:24:19Z
norm: '1'
sig: e8e17df7cf44dd1f
body_hash: 95d3f5234ef9017b
raw_hash: e8140813e08b7cc3
lines: 1-72
---

Automatic opsz must use rendered sp-to-dp size, not sp times fontScale or raw pixels: Android nonlinear scaling maps 18sp at scale 1.5 to 24dp. Manual opsz is literal axis units and must never accessibility-scale.
