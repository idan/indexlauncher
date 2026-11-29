---
id: 01M8MSZA8WBEM3BM06R1MJ0QT2
anchor: '@file'
created: 2026-11-29T23:24:19Z
norm: '1'
sig: 709d00b45a64eb73
body_hash: 5a551cae518fa8f8
raw_hash: 6322aabcbf41932e
lines: 1-85
---

Preview state is process-shared so separately instantiated Home and Settings repositories update together in multi-window. Refresh must not discard a pending preview, and Settings stopping must flush the coalesced write.
