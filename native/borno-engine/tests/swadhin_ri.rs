//! Swadhin only: words starting with "ri" give রি first, then ঋ, then রী, and ড়ি / ড়ী last.
use borno_engine::translit::swadhin_phonetic::SwadhinPhonetic;
use borno_engine::translit::get_phonetic_transliterator;

fn position(list: &[String], item: &str) -> usize {
    list.iter().position(|c| c == item).unwrap_or_else(|| panic!("{item} missing in {list:?}"))
}

#[test]
fn word_initial_ri_is_ri_first_then_rri() {
    let borno_plus = get_phonetic_transliterator("bn_swadhin").unwrap();
    assert_eq!(borno_plus.transliterate("riviu"), "রিভিউ");
    assert_eq!(borno_plus.transliterate("rikomend"), "রিকমেন্দ");
    let list = SwadhinPhonetic::suggest_transliterations("riviu");
    assert_eq!(list[0], "রিভিউ");
    assert!(position(&list, "রিভিউ") < position(&list, "ঋভিউ"));
    assert!(position(&list, "ঋভিউ") < position(&list, "রীভিউ"));
    assert!(position(&list, "রীভিউ") < position(&list, "\u{9dc}িভিউ"));
}

#[test]
fn ri_alone_keeps_the_requested_order() {
    let list = SwadhinPhonetic::suggest_transliterations("ri");
    assert_eq!(&list[..4], &["রি", "ঋ", "রী", "\u{9dc}ি"]);
}

#[test]
fn other_ri_inputs_are_not_touched() {
    let borno_plus = get_phonetic_transliterator("bn_swadhin").unwrap();
    assert_eq!(borno_plus.transliterate("Ri"), "\u{9dc}ি");
    assert_eq!(borno_plus.transliterate("rI"), "রী");
    assert_eq!(borno_plus.transliterate("arik"), SwadhinPhonetic::convert("arik"));
}
