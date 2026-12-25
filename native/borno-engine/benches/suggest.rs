use criterion::{criterion_group, criterion_main, Criterion, BenchmarkId};
use borno_engine::dictionary::combined_parser::CombinedParser;
use borno_engine::dictionary::binary_dict::BinaryDict;

/// Builds a realistic English dictionary with common words and frequencies.
fn build_en_dict() -> BinaryDict<'static> {
    let mut sample = String::from(
        "name=Benchmark English Dictionary;author=Benchmark;version=1;date=1700000000;license=MIT;\n",
    );
    let words = [
        ("hello", 500), ("world", 480), ("the", 950), ("and", 900),
        ("of", 850), ("to", 880), ("in", 820), ("is", 700),
        ("it", 650), ("you", 600), ("that", 580), ("was", 550),
        ("for", 540), ("on", 530), ("are", 520), ("as", 510),
        ("with", 500), ("his", 490), ("they", 480), ("at", 470),
        ("be", 460), ("this", 450), ("have", 440), ("from", 430),
        ("or", 420), ("one", 410), ("had", 400), ("by", 390),
        ("word", 380), ("but", 370), ("not", 360), ("what", 350),
        ("all", 340), ("were", 330), ("we", 320), ("when", 310),
        ("your", 300), ("can", 290), ("said", 280), ("there", 270),
        ("use", 260), ("an", 250), ("each", 240), ("which", 230),
        ("she", 220), ("do", 210), ("how", 200), ("their", 190),
        ("if", 180), ("will", 170), ("up", 160), ("other", 150),
        ("about", 140), ("out", 130), ("many", 120), ("then", 110),
        ("them", 100), ("these", 90), ("so", 80), ("some", 70),
        ("her", 60), ("would", 50), ("make", 40), ("like", 30),
        ("into", 20), ("time", 10), ("has", 5), ("look", 4),
        ("more", 3), ("write", 2), ("go", 1), ("see", 1),
        ("number", 1), ("no", 1), ("way", 1), ("could", 1),
        ("people", 1), ("my", 1), ("than", 1), ("first", 1),
        ("water", 1), ("been", 1), ("call", 1), ("who", 1),
        ("its", 1), ("now", 1), ("find", 1), ("long", 1),
        ("down", 1), ("day", 1), ("did", 1), ("get", 1),
        ("come", 1), ("made", 1), ("may", 1), ("part", 1),
    ];
    for (word, freq) in words {
        sample.push_str(&format!("word={},f={}\n", word, freq));
    }
    let parsed = CombinedParser::parse_str(&sample);
    let bytes = BinaryDict::compile_combined(&parsed);
    // Leak to get 'static lifetime (same pattern as the app does)
    let leaked: &'static [u8] = Box::leak(bytes.into_boxed_slice());
    BinaryDict::from_bytes(leaked).expect("valid compiled dict")
}

fn bench_suggest(c: &mut Criterion) {
    let dict = build_en_dict();
    let prox = borno_engine::dictionary::proximity::KeyProximity::qwerty();

    let mut group = c.benchmark_group("suggest");

    // Exact match
    group.bench_with_input(BenchmarkId::new("exact", "hello"), &"hello", |b, input| {
        b.iter(|| dict.suggest(input, 5, &prox))
    });

    // Prefix completion
    group.bench_with_input(BenchmarkId::new("prefix", "he"), &"he", |b, input| {
        b.iter(|| dict.suggest(input, 5, &prox))
    });

    // Single-character prefix (worst case: many candidates)
    group.bench_with_input(BenchmarkId::new("single_char", "t"), &"t", |b, input| {
        b.iter(|| dict.suggest(input, 10, &prox))
    });

    // Typo correction (transposition)
    group.bench_with_input(BenchmarkId::new("typo_transposition", "hte"), &"hte", |b, input| {
        b.iter(|| dict.suggest(input, 5, &prox))
    });

    // Typo correction (wrong character)
    group.bench_with_input(BenchmarkId::new("typo_wrong_char", "hallo"), &"hallo", |b, input| {
        b.iter(|| dict.suggest(input, 5, &prox))
    });

    // No match
    group.bench_with_input(BenchmarkId::new("no_match", "zzzzz"), &"zzzzz", |b, input| {
        b.iter(|| dict.suggest(input, 5, &prox))
    });

    group.finish();
}

fn bench_full_suggest_path(c: &mut Criterion) {
    // Build a dict and register it in the global registry, then benchmark
    // the full get_suggestions() path which includes Bengali normalization checks.
    let sample = "name=Bench;author=B;version=1;date=1;license=MIT;\nword=hello,f=500\nword=world,f=480\nword=the,f=950\n";
    let parsed = CombinedParser::parse_str(sample);
    let bytes = BinaryDict::compile_combined(&parsed);
    let temp_path = std::env::temp_dir().join("bench_suggest.dict");
    std::fs::write(&temp_path, &bytes).expect("write temp dict");

    assert!(borno_engine::dictionary::load_dictionary_path("bench_lang", &temp_path));

    c.bench_function("get_suggestions_full_path", |b| {
        b.iter(|| borno_engine::dictionary::get_suggestions("hel", "bench_lang", 5))
    });

    let _ = std::fs::remove_file(&temp_path);
}

criterion_group!(benches, bench_suggest, bench_full_suggest_path);
criterion_main!(benches);
