# Rust Benchmark Baseline

Baseline for `borno-engine` suggestion/trie performance.
Run with: `cargo bench` from `native/borno-engine/`

## Toolchain
- rustc 1.100.1 (20ddd0171 2026-11-25)
- cargo 1.100.1 (3acc79c0c 2026-11-05)
- criterion 0.5.1
- OS: Linux (sandbox)

## Results

### suggest() — direct BinaryDict lookup
| Case | Input | Time (mean) |
|------|-------|-------------|
| exact | `hello` | 5.52 µs |
| prefix | `he` | 2.14 µs |
| single_char | `t` | 3.43 µs |
| typo_transposition | `hte` | 2.34 µs |
| typo_wrong_char | `hallo` | 4.27 µs |
| no_match | `zzzzz` | 748 ns |

### get_suggestions() — full path (registry + normalization)
| Case | Time (mean) |
|------|-------------|
| `hel` → bench_lang | 993 ns |

## Notes
- Dictionary: ~80 common English words with frequency scores
- Proximity: QWERTY keyboard layout
- These are microbenchmarks on a small dictionary. Real-world dictionaries
  (en.dict: 3.3MB, bn.dict: 896K) will have different absolute times but
  relative comparisons remain valid.
