//! Swadhin phonetic engine (the "স্বাধীন" layout, id bn_swadhin).
//! It started as a clean-room port of Jayed Ahsan's BornoPhonetic transliterator from BornoTSF (GPL-3.0)
//! and has since been extended for Swadhin. Original reference:
//! https://github.com/JayedAhsan/BornoTSF/blob/main/layoutParsers/Transliterators/BornoPhonetic.hpp
//! The untouched upstream behaviour lives in borno_phonetic_original.rs.

use std::collections::{HashMap, HashSet};
use std::sync::OnceLock;

const HOSHONTO: &str = "\u{09CD}";
const ZWJ: &str = "\u{200D}";

#[derive(Clone, Copy, PartialEq, Eq)]
enum PrevTokenType {
    StartOfWord,
    Consonant,
    Vowel,
    Symbol,
    Other,
}

pub struct SwadhinPhonetic;

impl SwadhinPhonetic {
    pub fn convert(query: &str) -> String {
        let converted = Self::convert_mode(query, false);
        Self::word_initial_ri(query, converted)
    }

    /// Swadhin only: a word that starts with a lowercase "ri" is রি (র + ি) first, not ঋ.
    /// The ঋ form stays available as the next suggestion.
    fn word_initial_ri(input: &str, converted: String) -> String {
        if input.starts_with("ri") {
            if let Some(rest) = converted.strip_prefix('ঋ') {
                return format!("রি{rest}");
            }
        }
        converted
    }

    /// Swadhin only: orders the suggestions of a word starting with "ri" as
    /// রি first, then ঋ, then রী, and ড়ি / ড়ী last.
    fn order_word_initial_ri(input: &str, list: Vec<String>) -> Vec<String> {
        if !input.starts_with("ri") {
            return list;
        }
        let mut short_ri = Vec::new();
        let mut rri = Vec::new();
        let mut long_ri = Vec::new();
        let mut rest = Vec::new();
        for item in &list {
            if let Some(tail) = item.strip_prefix('ঋ') {
                short_ri.push(format!("রি{tail}"));
                rri.push(item.clone());
            } else if item.starts_with("রী") {
                long_ri.push(item.clone());
            } else {
                rest.push(item.clone());
            }
        }
        let mut seen = std::collections::HashSet::new();
        short_ri
            .into_iter()
            .chain(rri)
            .chain(long_ri)
            .chain(rest)
            .filter(|c| seen.insert(c.clone()))
            .collect()
    }

    pub fn convert_avro(query: &str) -> String {
        Self::convert_mode(query, true)
    }

    pub fn convert_mode(query: &str, is_avro: bool) -> String {
        Self::parse_mode(query, is_avro)
    }

    pub fn parse(input: &str) -> String {
        Self::parse_mode(input, false)
    }

    pub fn parse_mode(input: &str, is_avro: bool) -> String {
        if input.is_empty() {
            return String::new();
        }
        // Preserve the original Borno interpretation; the shorter "আ" is
        // offered separately by the Borno + suggestion engine.
        if input == "aa" {
            return "আআ".to_string();
        }

        // Handle escape backslashes
        if let Some(pos) = input.find('\\') {
            let mut k = 0;
            let bytes = input.as_bytes();
            while pos + k < input.len() && bytes[pos + k] == b'\\' {
                k += 1;
            }

            let left_text = &input[0..pos];
            let right_text = &input[pos + k..];

            if right_text.is_empty() {
                match k {
                    1 => format!("{}\\", Self::parse_segment_mode(left_text, is_avro)),
                    2 => left_text.to_string(),
                    3 => format!("{}\\", left_text),
                    4 => format!("{}\\\\", Self::parse_segment_mode(left_text, is_avro)),
                    _ if k % 2 == 1 => format!("{}{}", left_text, "\\".repeat((k - 1) / 2)),
                    _ => format!("{}{}", Self::parse_segment_mode(left_text, is_avro), "\\".repeat(k / 2)),
                }
            } else {
                match k {
                    1 => format!("{}\\{}", Self::parse_segment_mode(left_text, is_avro), Self::parse_mode(right_text, is_avro)),
                    2 => format!("{}{}", left_text, Self::parse_mode(right_text, is_avro)),
                    3 => format!("{}\\{}", left_text, Self::parse_mode(right_text, is_avro)),
                    4 => format!("{}\\\\{}", Self::parse_segment_mode(left_text, is_avro), Self::parse_mode(right_text, is_avro)),
                    _ if k % 2 == 1 => format!("{}{}{}", left_text, "\\".repeat((k - 1) / 2), Self::parse_mode(right_text, is_avro)),
                    _ => format!("{}{}{}", Self::parse_segment_mode(left_text, is_avro), "\\".repeat(k / 2), Self::parse_mode(right_text, is_avro)),
                }
            }
        } else {
            Self::parse_segment_mode(input, is_avro)
        }
    }

    pub fn parse_segment(input: &str) -> String {
        Self::parse_segment_mode(input, false)
    }

    pub fn parse_segment_mode(input: &str, is_avro: bool) -> String {
        if input.is_empty() {
            return String::new();
        }

        let corrected = Self::case_handle(input);
        let tokens = Self::tokenize_mode(&corrected, is_avro);
        let mut output = String::with_capacity(corrected.len() * 3);
        let mut last_type = PrevTokenType::StartOfWord;
        let mut last_vowel_token: Option<&str> = None;
        let mut prev_vowel_token: Option<&str> = None;

        let phola_map = Self::get_phola_map();
        let consonants_map = Self::get_consonants_map();
        let conjuncts_map = Self::get_conjuncts_map();
        let symbol_map = Self::get_symbol_map(is_avro);
        let diacritics_map = Self::get_diacritics_map(is_avro);
        let punctuations_map = Self::get_punctuations_map();
        let digits_map = Self::get_digits_map();
        let initial_map = Self::get_initial_map();
        let vowel_signs_map = Self::get_vowel_signs_map();
        let after_vowel_map = Self::get_after_vowel_map();
        let reph_map = Self::get_reph_map();

        let mut i = 0;
        let token_count = tokens.len();

        while i < token_count {
            let token = tokens[i];

            if token == " " {
                output.push(' ');
                last_type = PrevTokenType::StartOfWord;
                i += 1;
                continue;
            }

            // Special token 'w'
            if token == "w" {
                if last_type == PrevTokenType::Consonant {
                    output.push_str(HOSHONTO);
                    output.push_str(phola_map.get("w").unwrap_or(&"ব"));
                    last_type = PrevTokenType::Consonant;
                } else if last_type == PrevTokenType::Symbol {
                    output.push_str(phola_map.get("w").unwrap_or(&"ব"));
                    last_type = PrevTokenType::Consonant;
                } else {
                    if i + 1 < token_count && tokens[i + 1] == "a" {
                        output.push_str("ওয়া");
                        i += 1;
                    } else if i + 1 < token_count && tokens[i + 1] == "e" {
                        output.push_str("ওয়ে");
                        i += 1;
                    } else {
                        output.push_str("ও");
                    }
                    last_type = PrevTokenType::Vowel;
                }
                i += 1;
                continue;
            }

            // Special token 'x'
            if token == "x" {
                if last_type == PrevTokenType::StartOfWord {
                    output.push_str("এক্স");
                } else {
                    output.push_str("ক্স");
                }
                last_type = PrevTokenType::Consonant;
                i += 1;
                continue;
            }

            // Special token 'rri'
            if token == "rri" {
                let next_is_backtick = i + 1 < token_count && tokens[i + 1] == "`";
                if next_is_backtick {
                    output.push_str("ৃ");
                } else if last_type != PrevTokenType::Consonant || last_type == PrevTokenType::StartOfWord {
                    output.push_str("ঋ");
                } else {
                    output.push_str("ৃ");
                }
                last_type = PrevTokenType::Vowel;
                i += 1;
                continue;
            }

            // In Borno Phonetic (!is_avro), capital 'A' after a non-start token produces chandrabindu ('ঁ')
            if !is_avro && token == "A" {
                if last_type != PrevTokenType::StartOfWord {
                    output.push_str("ঁ");
                    last_type = PrevTokenType::Symbol;
                    i += 1;
                    continue;
                }
            }

            if let Some(val) = symbol_map.get(token) {
                output.push_str(val);
                last_type = PrevTokenType::Symbol;
                i += 1;
                continue;
            }

            if let Some(val) = digits_map.get(token) {
                output.push_str(val);
                last_type = PrevTokenType::Other;
                i += 1;
                continue;
            }

            if let Some(val) = punctuations_map.get(token) {
                output.push_str(val);
                last_type = PrevTokenType::Other;
                i += 1;
                continue;
            }

            if let Some(val) = reph_map.get(token) {
                if last_type == PrevTokenType::Consonant {
                    output.push_str(HOSHONTO);
                    output.push_str("রর");
                    last_type = PrevTokenType::Consonant;
                } else {
                    let mut cond_reph = false;
                    if i + 1 < token_count {
                        let next = tokens[i + 1];
                        let next_is_vowel = initial_map.contains_key(next);
                        if !next_is_vowel && next != "r" && next != "R" {
                            cond_reph = true;
                        }
                    }
                    if cond_reph {
                        output.push_str(val);
                        last_type = PrevTokenType::Other;
                    } else {
                        output.push_str("রর");
                        last_type = PrevTokenType::Consonant;
                    }
                }
                i += 1;
                continue;
            }

            if let Some(val) = diacritics_map.get(token) {
                output.push_str(val);
                if token == ",," || token == ",." || token == ",.." || token == "hs" {
                    last_type = PrevTokenType::Consonant;
                } else {
                    last_type = PrevTokenType::Vowel;
                }
                i += 1;
                continue;
            }

            if let Some(val) = conjuncts_map.get(token) {
                output.push_str(val);
                last_type = PrevTokenType::Consonant;
                i += 1;
                continue;
            }

            // Treat m as a phola only immediately after a consonant. After a
            // vowel it must remain the ordinary consonant ম (e.g. ami -> আমি).
            if token == "m" && last_type == PrevTokenType::Consonant {
                output.push_str(HOSHONTO);
                output.push_str("ম");
                last_type = PrevTokenType::Consonant;
                i += 1;
                continue;
            }

            if let Some(val) = phola_map.get(token) {
                if last_type == PrevTokenType::Consonant {
                    if token == "y" || token == "z" || token == "Z" {
                        let prev_is_r = i > 0 && tokens[i - 1] == "r";
                        if prev_is_r {
                            let mut prev2_is_special = false;
                            if i >= 2 {
                                let prev2 = tokens[i - 2];
                                if (consonants_map.contains_key(prev2) || conjuncts_map.contains_key(prev2))
                                    && prev2 != "r" && prev2 != "y" && prev2 != "w" && prev2 != "x"
                                {
                                    prev2_is_special = true;
                                }
                            }
                            if prev2_is_special {
                                output.push_str(HOSHONTO);
                                output.push_str(val);
                            } else {
                                output.push_str(ZWJ);
                                output.push_str(HOSHONTO);
                                output.push_str(val);
                            }
                        } else {
                            output.push_str(HOSHONTO);
                            output.push_str(val);
                        }
                    } else if token == "r" {
                        if output.ends_with("\u{09CD}র") {
                            output.push_str("র");
                        } else {
                            output.push_str(HOSHONTO);
                            output.push_str(val);
                        }
                    } else {
                        output.push_str(HOSHONTO);
                        output.push_str(val);
                    }
                } else {
                    if token == "r" { output.push_str("র"); }
                    else if token == "R" { output.push_str("ড়"); }
                    else if token == "y" || token == "Y" { output.push_str("য়"); }
                    else if token == "z" || token == "Z" { output.push_str("য"); }
                    else if token == "m" { output.push_str("ম"); }
                }
                last_type = PrevTokenType::Consonant;
                i += 1;
                continue;
            }

            if let Some(val) = consonants_map.get(token) {
                output.push_str(val);
                last_type = PrevTokenType::Consonant;
                i += 1;
                continue;
            }

            if let Some(val) = initial_map.get(token) {
                if last_type == PrevTokenType::Consonant {
                    if token == "o" {
                        // Inherent 'o' elision: empty string
                    } else if let Some(sign) = vowel_signs_map.get(token) {
                        output.push_str(sign);
                    }
                    prev_vowel_token = None;
                    last_vowel_token = Some(token);
                } else if last_type == PrevTokenType::Vowel {
                    if token == "o" {
                        output.push_str("ও");
                    } else if is_avro && (token == "a" || token == "A") && last_vowel_token != Some("a") && last_vowel_token != Some("A") {
                        output.push_str("য়া");
                    } else if !is_avro && (token == "a" || token == "A") && (last_vowel_token == Some("i") || last_vowel_token == Some("I")) && (prev_vowel_token == Some("a") || prev_vowel_token == Some("A")) {
                        output.push_str("য়া");
                    } else if let Some(after) = after_vowel_map.get(token) {
                        output.push_str(after);
                    }
                    prev_vowel_token = last_vowel_token;
                    last_vowel_token = Some(token);
                } else {
                    output.push_str(val);
                    prev_vowel_token = None;
                    last_vowel_token = Some(token);
                }
                last_type = PrevTokenType::Vowel;
                i += 1;
                continue;
            }

            output.push_str(token);
            last_type = PrevTokenType::Other;
            i += 1;
        }

        Self::remove_consecutive_kar_signs(output)
    }

    fn case_handle(input: &str) -> String {
        let mut result = String::with_capacity(input.len());
        for c in input.chars() {
            match c {
                'a' | 'A' | 'o' | 'O' | 'i' | 'I' | 'u' | 'U' | 'd' | 'D' | 'g' | 'G' | 'j' | 'J'
                | 'n' | 'N' | 'r' | 'R' | 's' | 'S' | 't' | 'T' | 'y' | 'Y' | 'z' | 'Z' | 'h'
                | 'H' | 'C' | 'K' | 'x' | 'X' => result.push(c),
                other => {
                    if other.is_ascii_uppercase() {
                        result.push(other.to_ascii_lowercase());
                    } else {
                        result.push(other);
                    }
                }
            }
        }
        result
    }

    pub fn tokenize(text: &str) -> Vec<&str> {
        Self::tokenize_mode(text, false)
    }

    pub fn tokenize_mode(text: &str, is_avro: bool) -> Vec<&str> {
        let mut tokens = Vec::with_capacity(text.len());
        if text.is_empty() {
            return tokens;
        }

        let keys_set = Self::get_global_keys_set(is_avro);
        let max_len = 5;
        let mut i = 0;
        let len = text.len();

        while i < len {
            let mut matched = false;
            let remaining = len - i;
            let check_len = max_len.min(remaining);

            for l in (1..=check_len).rev() {
                if let Some(segment) = text.get(i..i + l) {
                    // "ai" is an independent-vowel shortcut; inside a word,
                    // preserve the ordinary a+i sequence (e.g. vaia -> ভাইয়া).
                    if matches!(segment, "ai" | "ee" | "oo")
                        && i > 0
                        && text[..i].chars().last() != Some(' ')
                    {
                        continue;
                    }
                    // Preserve the legacy Borno spelling aa -> আআ at word start;
                    // the single-আ shortcut remains available as a suggestion.
                    if segment == "aa" && (i == 0 || text[..i].chars().last() == Some(' ')) {
                        continue;
                    }
                    // ri is a dependent ঋ-sign after a consonant, but in
                    // sequences such as toiri it must remain r + i.
                    if segment == "ri"
                        && i > 0
                        && text[..i].chars().last().map_or(false, |c| "aeiouAEIOU".contains(c))
                    {
                        continue;
                    }
                    if keys_set.contains(segment) {
                        // Lookahead collision resolver for 'r' followed by 'ri'
                        if l > 2 && segment.ends_with('r') && i + l + 2 <= len {
                            if let Some(next_two) = text.get(i + l..i + l + 2) {
                                if next_two == "ri" {
                                    if let Some(shorter) = segment.get(0..l - 1) {
                                        if keys_set.contains(shorter) {
                                            tokens.push(shorter);
                                            i += l - 1;
                                            matched = true;
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        // Prefer the explicit ri vowel sign over a shorter
                        // conjunct ending in r (kri -> কৃ, krri -> ক্রি).
                        if l > 1 && segment.ends_with('r') && i + l < len {
                            if let Some(next_one) = text.get(i + l..i + l + 1) {
                                if next_one == "i" && keys_set.contains("ri") {
                                    if let Some(shorter) = segment.get(0..l - 1) {
                                        if keys_set.contains(shorter) {
                                            tokens.push(shorter);
                                            i += l - 1;
                                            matched = true;
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        // Lookahead collision resolver for 'T' followed by 'H'
                        if l > 1 && segment.ends_with('T') && i + l < len {
                            if let Some(next_one) = text.get(i + l..i + l + 1) {
                                if next_one == "H" {
                                    if let Some(shorter) = segment.get(0..l - 1) {
                                        if keys_set.contains(shorter) {
                                            tokens.push(shorter);
                                            i += l - 1;
                                            matched = true;
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        tokens.push(segment);
                        i += l;
                        matched = true;
                        break;
                    }
                }
            }

            if !matched {
                if let Some(ch) = text[i..].chars().next() {
                    let ch_len = ch.len_utf8();
                    tokens.push(&text[i..i + ch_len]);
                    i += ch_len;
                } else {
                    i += 1;
                }
            }
        }

        tokens
    }

    fn remove_consecutive_kar_signs(s: String) -> String {
        let mut prev_kar = false;
        let mut has_consecutive = false;
        for c in s.chars() {
            let is_kar = Self::is_kar_sign(c);
            if prev_kar && is_kar {
                has_consecutive = true;
                break;
            }
            prev_kar = is_kar;
        }
        if !has_consecutive {
            return s;
        }

        let mut chars: Vec<char> = s.chars().collect();
        for i in 1..chars.len() {
            if Self::is_kar_sign(chars[i - 1]) && Self::is_kar_sign(chars[i]) {
                chars[i] = Self::get_corresponding_vowel(chars[i]);
            }
        }

        chars.into_iter().collect()
    }

    fn is_kar_sign(c: char) -> bool {
        let code = c as u32;
        (0x09BE..=0x09C4).contains(&code)
            || (0x09C7..=0x09C8).contains(&code)
            || (0x09CB..=0x09CC).contains(&code)
            || code == 0x09D7
    }

    fn get_corresponding_vowel(sign: char) -> char {
        match sign as u32 {
            0x09BE => '\u{0986}', // আ
            0x09BF => '\u{0987}', // ই
            0x09C0 => '\u{0988}', // ঈ
            0x09C1 => '\u{0989}', // উ
            0x09C2 => '\u{098A}', // ঊ
            0x09C3 => '\u{098B}', // ঋ
            0x09C7 => '\u{098F}', // এ
            0x09C8 => '\u{0990}', // ঐ
            0x09CB => '\u{0993}', // ও
            0x09CC | 0x09D7 => '\u{0994}', // ঔ
            _ => sign,
        }
    }

    fn get_symbol_map(is_avro: bool) -> &'static HashMap<&'static str, &'static str> {
        if is_avro {
            static AVRO_MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
            AVRO_MAP.get_or_init(|| {
                let mut map = Self::build_symbol_map();
                map.insert("cb", "ঁ");
                map.insert("qq", "ঁ");
                map.insert("HH", "ঃ");
                map
            })
        } else {
            static BORNO_MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
            BORNO_MAP.get_or_init(Self::build_symbol_map)
        }
    }

    fn get_initial_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_initial_map)
    }

    fn get_after_vowel_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_after_vowel_map)
    }

    fn get_vowel_signs_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_vowel_signs_map)
    }

    fn get_consonants_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_consonants_map)
    }

    fn get_conjuncts_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_conjuncts_map)
    }

    fn get_phola_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_phola_map)
    }

    fn get_reph_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_reph_map)
    }

    fn get_diacritics_map(is_avro: bool) -> &'static HashMap<&'static str, &'static str> {
        if is_avro {
            static AVRO_MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
            AVRO_MAP.get_or_init(|| {
                let mut map = Self::build_diacritics_map();
                map.insert("hs", HOSHONTO);
                map
            })
        } else {
            static BORNO_MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
            BORNO_MAP.get_or_init(Self::build_diacritics_map)
        }
    }

    fn get_punctuations_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_punctuations_map)
    }

    fn get_digits_map() -> &'static HashMap<&'static str, &'static str> {
        static MAP: OnceLock<HashMap<&'static str, &'static str>> = OnceLock::new();
        MAP.get_or_init(Self::build_digits_map)
    }

    fn get_global_keys_set(is_avro: bool) -> &'static HashSet<&'static str> {
        if is_avro {
            static AVRO_KEYS_SET: OnceLock<HashSet<&'static str>> = OnceLock::new();
            AVRO_KEYS_SET.get_or_init(|| {
                let mut set = Self::get_global_keys_set(false).clone();
                set.insert("cb");
                set.insert("qq");
                set.insert("HH");
                set.insert("hs");
                set
            })
        } else {
            static BORNO_KEYS_SET: OnceLock<HashSet<&'static str>> = OnceLock::new();
            BORNO_KEYS_SET.get_or_init(|| {
                let mut set = HashSet::new();
                for k in Self::get_symbol_map(false).keys() { set.insert(*k); }
                for k in Self::get_initial_map().keys() { set.insert(*k); }
                for k in Self::get_after_vowel_map().keys() { set.insert(*k); }
                for k in Self::get_vowel_signs_map().keys() { set.insert(*k); }
                for k in Self::get_consonants_map().keys() { set.insert(*k); }
                for k in Self::get_conjuncts_map().keys() { set.insert(*k); }
                for k in Self::get_diacritics_map(false).keys() { set.insert(*k); }
                for k in Self::get_punctuations_map().keys() { set.insert(*k); }
                for k in Self::get_phola_map().keys() { set.insert(*k); }
                for k in Self::get_reph_map().keys() { set.insert(*k); }
                for k in Self::get_digits_map().keys() { set.insert(*k); }
                set.insert("rri");
                set
            })
        }
    }

    fn build_symbol_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("ng", "ং"), ("TH", "ৎ"), ("X", "ৎ"), ("t``", "ৎ"),
            ("xx", "ঁ"), ("::", "ঃ"), ("ff", "ঃ"), ("hh", "ঃ"), ("~", "ঁ")
        ])
    }

    fn build_initial_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("a", "আ"), ("A", "আ"), ("i", "ই"), ("I", "ঈ"), ("ee", "ঈ"),
            ("u", "উ"), ("U", "ঊ"), ("oo", "উ"), ("e", "এ"), ("E", "এ"),
            ("o", "অ"), ("O", "ও"), ("oi", "ঐ"), ("oI", "অই"), ("Oi", "ঐ"), ("OOi", "ওই"), ("OI", "ঐ"),
            ("ou", "ঔ"), ("Ou", "ঔ"), ("OU", "ঔ"), ("ri", "ঋ"), ("rri", "ঋ"), ("ai", "এআই"), ("aI", "আই")
        ])
    }

    fn build_after_vowel_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("a", "আ"), ("A", "আ"), ("aa", "আ"), ("i", "ই"), ("I", "ঈ"), ("ee", "ঈ"),
            ("u", "উ"), ("U", "ঊ"), ("e", "এ"), ("E", "এ"),
            ("o", "অ"), ("O", "ও"), ("oi", "ঐ"), ("Oi", "ঐ"), ("OI", "ঐ"),
            ("ou", "ঔ"), ("Ou", "ঔ"), ("OU", "ঔ"), ("ri", "ঋ"), ("rri", "ঋ")
        ])
    }

    fn build_vowel_signs_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("a", "া"), ("A", "া"), ("aa", "া"), ("i", "ি"), ("I", "ী"), ("ii", "ী"),
            ("u", "ু"), ("U", "ূ"), ("uu", "ূ"), ("e", "ে"), ("E", "ে"),
            ("o", ""), ("O", "ো"), ("oi", "ৈ"), ("Oi", "ৈ"), ("OI", "ৈ"),
            ("ou", "ৌ"), ("Ou", "ৌ"), ("OU", "ৌ"), ("ri", "ৃ")
        ])
    }

    fn build_consonants_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("k", "ক"), ("K", "ক"), ("kh", "খ"), ("g", "গ"), ("G", "গ"), ("gh", "ঘ"), ("Gh", "ঘ"),
            ("Ng", "ঙ"), ("NG", "ঞ"), ("c", "চ"), ("ch", "ছ"), ("Ch", "ছ"), ("j", "জ"), ("J", "জ"),
            ("jh", "ঝ"), ("t", "ত"), ("th", "থ"), ("T", "ট"), ("Th", "ঠ"), ("d", "দ"),
            ("dh", "ধ"), ("D", "ড"), ("Dh", "ঢ"), ("n", "ন"), ("N", "ণ"), ("p", "প"),
            ("ph", "ফ"), ("f", "ফ"), ("b", "ব"), ("bh", "ভ"), ("v", "ভ"), ("m", "ম"),
            ("z", "য"), ("y", "য়"), ("Y", "য়"), ("r", "র"), ("R", "ড়"), ("Rh", "ঢ়"),
            ("l", "ল"), ("s", "স"), ("S", "শ"), ("sh", "শ"), ("Sh", "ষ"), ("SH", "ষ"),
            ("h", "হ"), ("H", "হ"), ("q", "ক"), ("x", "ক্স")
        ])
    }

    fn build_conjuncts_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("kkhN", "ক্ষ্ণ"), ("kShN", "ক্ষ্ণ"), ("kkhm", "ক্ষ্ম"), ("kShm", "ক্ষ্ম"),
            ("kxN", "ক্ষ্ণ"), ("kxm", "ক্ষ্ম"), ("kkh", "ক্ষ"), ("kSh", "ক্ষ"),
            ("ksh", "ক্শ"), ("Ksh", "ক্ষ"), ("kx", "ক্ষ"), ("kk", "ক্ক"), ("kT", "ক্ট"),
            ("kt", "ক্ত"), ("km", "ক্ম"), ("kl", "ক্ল"), ("ks", "ক্স"),
            ("ghn", "ঘ্ন"), ("Ghn", "ঘ্ন"), ("gdh", "গ্ধ"), ("Gdh", "গ্ধ"),
            ("gN", "গ্ণ"), ("GN", "গ্ণ"), ("gn", "গ্ন"), ("Gn", "গ্ন"),
            ("gm", "গ্ম"), ("Gm", "গ্ম"), ("gl", "গ্ল"), ("Gl", "গ্ল"),
            ("gg", "জ্ঞ"), ("GG", "জ্ঞ"), ("Gg", "জ্ঞ"), ("gG", "জ্ঞ"),
            ("nch", "ঞ্ছ"), ("njh", "ঞ্ঝ"), ("ndh", "ন্ধ"), ("nTh", "ন্ঠ"),
            ("nth", "ন্থ"), ("nj", "ঞ্জ"), ("nn", "ন্ন"), ("nm", "ন্ম"),
            ("nd", "ন্দ"), ("nT", "ন্ট"), ("nD", "ন্ড"), ("nt", "ন্ত"),
            ("ns", "ন্স"), ("nc", "ঞ্চ"),
            ("NgkSh", "ঙ্ক্ষ"), ("Ngkkh", "ঙ্ক্ষ"), ("NGch", "ঞ্ছ"), ("Nggh", "ঙ্ঘ"),
            ("Ngkh", "ঙ্খ"), ("NGjh", "ঞ্ঝ"), ("ngOI", "ঙ্গৈ"), ("ngOU", "ঙ্গৌ"),
            ("Ngkx", "ঙ্ক্ষ"), ("NGc", "ঞ্চ"), ("ngh", "ঙ্ঘ"), ("ngH", "ংহ"), ("Ngk", "ঙ্ক"),
            ("Ngx", "ঙ্ক্ষ"), ("Ngg", "ঙ্গ"), ("Ngm", "ঙ্ম"), ("NGj", "ঞ্জ"),
            ("NTh", "ণ্ঠ"), ("nkh", "ঙ্খ"), ("ngo", "ঙ্গ"), ("nga", "ঙ্গা"),
            ("ngi", "ঙ্গি"), ("ngI", "ঙ্গী"), ("ngu", "ঙ্গু"), ("ngU", "ঙ্গূ"),
            ("nge", "ঙ্গে"), ("ngO", "ঙ্গো"), ("NDh", "ণ্ঢ"), ("nsh", "নশ"),
            ("Ngr", "ঙ্র"), ("NGr", "ঞ্র"), ("Ng", "ঙ"),
            ("NG", "ঞ"), ("nk", "ঙ্ক"), ("NN", "ণ্ণ"),
            ("Nn", "ণ্ণ"), ("Nm", "ণ্ম"), ("NT", "ণ্ট"), ("ND", "ণ্ড"),
            ("cNG", "চ্ঞ"), ("cch", "চ্ছ"), ("cc", "চ্চ"),
            ("jjh", "জ্ঝ"), ("jNG", "জ্ঞ"), ("jj", "জ্জ"),
            ("tth", "ত্থ"), ("tn", "ত্ন"), ("tm", "ত্ম"), ("tt", "ত্ত"),
            ("TT", "ট্ট"), ("Tm", "ট্ম"),
            ("dhn", "ধ্ন"), ("dhm", "ধ্ম"), ("dgh", "দ্ঘ"), ("ddh", "দ্ধ"),
            ("dbh", "দ্ভ"), ("dv", "দ্ভ"), ("dm", "দ্ম"), ("dg", "দ্গ"),
            ("dd", "দ্দ"), ("DD", "ড্ড"),
            ("phl", "ফ্ল"), ("pT", "প্ট"), ("pt", "প্ত"), ("pn", "প্ন"),
            ("pp", "প্প"), ("pl", "প্ল"), ("ps", "প্স"), ("fl", "ফ্ল"),
            ("bdh", "ব্ধ"), ("bhl", "ভ্ল"), ("bj", "ব্জ"), ("bd", "ব্দ"),
            ("bb", "ব্ব"), ("bl", "ব্ল"), ("vl", "ভ্ল"),
            ("mth", "ম্থ"), ("mph", "ম্ফ"), ("mbh", "ম্ভ"), ("mpl", "মপ্ল"),
            ("mn", "ম্ন"), ("mp", "ম্প"), ("mv", "ম্ভ"), ("mm", "ম্ম"),
            ("ml", "ম্ল"), ("mb", "ম্ব"), ("mf", "ম্ফ"),
            ("Rg", "ড়্গ"),
            ("oZ", "অ্য"), ("kO", "কও"),
            ("lbh", "ল্ভ"), ("ldh", "ল্ধ"), ("lkh", "ল্খ"), ("lgh", "ল্ঘ"),
            ("lph", "ল্ফ"), ("lk", "ল্ক"), ("lg", "ল্গ"), ("lT", "ল্ট"),
            ("lD", "ল্ড"), ("lp", "ল্প"), ("lv", "ল্ভ"), ("lm", "ল্ম"),
            ("ll", "ল্ল"), ("lb", "ল্ব"),
            ("shch", "শ্ছ"), ("Sch", "শ্ছ"), ("skl", "স্ক্ল"), ("skh", "স্খ"),
            ("sth", "স্থ"), ("sph", "স্ফ"), ("shc", "শ্চ"), ("sht", "শ্ত"),
            ("shn", "শ্ন"), ("shm", "শ্ম"), ("spl", "স্প্ল"), ("shl", "শ্ল"),
            ("sk", "স্ক"), ("Sc", "শ্চ"), ("sT", "স্ট"), ("st", "স্ত"),
            ("sn", "স্ন"), ("sp", "স্প"), ("sf", "স্ফ"), ("sm", "স্ম"),
            ("sl", "স্ল"),
            ("ShTh", "ষ্ঠ"), ("Shph", "ষ্ফ"), ("Shk", "ষ্ক"), ("ShT", "ষ্ট"),
            ("ShN", "ষ্ণ"), ("Shp", "ষ্প"), ("Shf", "ষ্ফ"), ("Shm", "ষ্ম"),
            ("SHTh", "ষ্ঠ"), ("SHph", "ষ্ফ"), ("SHk", "ষ্ক"), ("SHT", "ষ্ট"),
            ("SHN", "ষ্ণ"), ("SHp", "ষ্প"), ("SHf", "ষ্ফ"), ("SHm", "ষ্ম"),
            ("Sn", "শ্ন"), ("Sm", "শ্ম"), ("Sl", "শ্ল"),
            ("hN", "হ্ণ"), ("hn", "হ্ন"), ("hm", "হ্ম"), ("hl", "হ্ল"),
            // Additional Borno + mappings requested by the user.
            ("kr", "ক্র"), ("kri", "কৃ"), ("krri", "ক্রি"), ("ky", "ক্য"), ("kw", "ক্ব"), ("kn", "ক্ন"),
            ("gd", "গ্দ"), ("gr", "গ্র"), ("jn", "জ্ঞ"), ("jbr", "জ্বর"),
            ("Tt", "ট্ট"), ("ttr", "ত্ত্র"), ("Tr", "ট্র"), ("tr", "ত্র"),
            ("tk", "ত্ক"), ("nD", "ন্ড"), ("rT", "র্ট"), ("rD", "র্ড"), ("rN", "র্ন"),
            ("gG", "গ্গ"), ("dr", "দ্র"), ("dn", "দ্ন"), ("dhy", "ধ্য"),
            ("nr", "ন্র"), ("rk", "র্ক"), ("rg", "র্গ"), ("rj", "র্জ"),
            ("rt", "র্ত"), ("rd", "র্দ"), ("rm", "র্ম"), ("rn", "র্ণ"), ("rl", "র্ল"),
            ("rksh", "র্ক্ষ"), ("spr", "স্প্র"), ("str", "স্ত্র"), ("sr", "স্র"),
            ("shr", "শ্র"), ("shTh", "ষ্ঠ"), ("shN", "ষ্ণ"),
            ("hr", "হ্র"), ("hy", "হ্য"), ("bhy", "ভ্য"), ("my", "ম্য"), ("mr", "ম্র")
        ])
    }

    fn build_phola_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("y", "য"), ("z", "য"), ("Z", "য"), ("r", "র"), ("w", "ব")
        ])
    }

    fn build_reph_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([("rr", "র্")])
    }

    fn build_diacritics_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("^`", "^"), (":`", ":"),
            (",,", HOSHONTO), (",.", "\u{09CD}\u{200C}"), (",..", "\u{09CD}\u{200D}"),
            ("a`", "া"), ("i`", "ি"), ("I`", "ী"), ("u`", "ু"), ("U`", "ূ"),
            ("e`", "ে"), ("o`", ""), ("O`", "ো"), ("OI`", "ৈ"), ("OU`", "ৌ"),
            ("rri`", "ৃ"), ("./", "়")
        ])
    }

    fn build_punctuations_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            ("`", ""), ("``", "`"), (".", "।"), ("..", "।।"), ("...", "..."),
            ("$$", "$"), (",", ","), ("$", "৳"), ("$%", "₹")
        ])
    }

    fn build_digits_map() -> HashMap<&'static str, &'static str> {
        HashMap::from([
            (".1", ".১"), (".2", ".২"), (".3", ".৩"), (".4", ".৪"), (".5", ".৫"),
            (".6", ".৬"), (".7", ".৭"), (".8", ".৮"), (".9", ".৯"), (".0", ".০"),
            ("1", "১"), ("2", "২"), ("3", "৩"), ("4", "৪"), ("5", "৫"),
            ("6", "৬"), ("7", "৭"), ("8", "৮"), ("9", "৯"), ("0", "০")
        ])
    }

    pub fn is_bengali_consonant(c: char) -> bool {
        let code = c as u32;
        (0x0995..=0x09B9).contains(&code) || (0x09DC..=0x09DF).contains(&code) || code == 0x09CE
    }

    fn independent_vowel_to_keys(c: char) -> Option<Vec<char>> {
        match c as u32 {
            0x0985 => Some(vec!['o']),                // অ
            0x0986 => Some(vec!['a']),                // আ
            0x0987 | 0x0988 => Some(vec!['i']),       // ই, ঈ
            0x0989 | 0x098A => Some(vec!['u']),       // উ, ঊ
            0x098B => Some(vec!['r', 'i']),           // ঋ
            0x098F => Some(vec!['e']),                // এ
            0x0990 => Some(vec!['o', 'i']),           // ঐ
            0x0993 => Some(vec!['o']),                // ও
            0x0994 => Some(vec!['o', 'u']),           // ঔ
            _ => None,
        }
    }

    fn consonant_to_keys(c: char) -> Option<Vec<Vec<char>>> {
        match c {
            'ক' => Some(vec![vec!['k']]),
            'খ' => Some(vec![vec!['k', 'h']]),
            'গ' => Some(vec![vec!['g']]),
            'ঘ' => Some(vec![vec!['g', 'h']]),
            'ঙ' => Some(vec![vec!['n', 'g']]),
            'চ' => Some(vec![vec!['c']]),
            'ছ' => Some(vec![vec!['c', 'h']]),
            'জ' => Some(vec![vec!['j']]),
            'ঝ' => Some(vec![vec!['j', 'h']]),
            'ঞ' => Some(vec![vec!['n', 'g'], vec!['n']]),
            'ট' => Some(vec![vec!['t']]),
            'ঠ' => Some(vec![vec!['t', 'h']]),
            'ড' => Some(vec![vec!['d']]),
            'ঢ' => Some(vec![vec!['d', 'h']]),
            'ণ' => Some(vec![vec!['n']]),
            'ত' => Some(vec![vec!['t']]),
            'থ' => Some(vec![vec!['t', 'h']]),
            'দ' => Some(vec![vec!['d']]),
            'ধ' => Some(vec![vec!['d', 'h']]),
            'ন' => Some(vec![vec!['n']]),
            'প' => Some(vec![vec!['p']]),
            'ফ' => Some(vec![vec!['f'], vec!['p', 'h']]),
            'ব' => Some(vec![vec!['b']]),
            'ভ' => Some(vec![vec!['b', 'h'], vec!['v']]),
            'ম' => Some(vec![vec!['m']]),
            'য' => Some(vec![vec!['z'], vec!['j']]),
            'র' => Some(vec![vec!['r']]),
            'ল' => Some(vec![vec!['l']]),
            'শ' => Some(vec![vec!['s', 'h'], vec!['s']]),
            'ষ' => Some(vec![vec!['s', 'h'], vec!['s']]),
            'স' => Some(vec![vec!['s']]),
            'হ' => Some(vec![vec!['h']]),
            'ড়' => Some(vec![vec!['r']]),
            'ঢ়' => Some(vec![vec!['r', 'h']]),
            'য়' => Some(vec![vec!['y']]),
            'ৎ' => Some(vec![vec!['t']]),
            _ => None,
        }
    }

    /// Decomposes a target Bengali word into its canonical Latin phonetic key sequences on QWERTY.
    pub fn to_phonetic_keys(word: &str) -> Vec<Vec<char>> {
        let chars: Vec<char> = word.chars().collect();
        if chars.is_empty() {
            return Vec::new();
        }

        let mut paths: Vec<Vec<char>> = vec![Vec::new()];
        let len = chars.len();
        let mut i = 0;

        while i < len {
            let c = chars[i];
            let next = chars.get(i + 1).copied();

            if Self::is_kar_sign(c) {
                if c as u32 == 0x09BE && paths.len() <= 2 {
                    let mut alt_paths = Vec::with_capacity(paths.len() * 2);
                    for p in &paths {
                        let mut p1 = p.clone();
                        p1.push('a');
                        alt_paths.push(p1);

                        let mut p2 = p.clone();
                        p2.push('e');
                        alt_paths.push(p2);
                    }
                    paths = alt_paths;
                    i += 1;
                    continue;
                }

                let kar_keys = match c as u32 {
                    0x09BE => vec!['a'],
                    0x09BF | 0x09C0 => vec!['i'],
                    0x09C1 | 0x09C2 => vec!['u'],
                    0x09C3 => vec!['r', 'i'],
                    0x09C7 => vec!['e'],
                    0x09C8 => vec!['o', 'i'],
                    0x09CB => vec!['o'],
                    0x09CC | 0x09D7 => vec!['o', 'u'],
                    _ => vec!['a'],
                };
                for path in &mut paths {
                    path.extend(&kar_keys);
                }
                i += 1;
                continue;
            }

            if let Some(v_keys) = Self::independent_vowel_to_keys(c) {
                if c == 'অ' && i == 0 {
                    let mut alt_paths = Vec::with_capacity(paths.len() * 2);
                    for p in &paths {
                        let mut p1 = p.clone();
                        p1.push('o');
                        alt_paths.push(p1);
                        let mut p2 = p.clone();
                        p2.push('a');
                        alt_paths.push(p2);
                    }
                    paths = alt_paths;
                } else {
                    for path in &mut paths {
                        path.extend(&v_keys);
                    }
                }
                i += 1;
                continue;
            }

            if let Some(c_variants) = Self::consonant_to_keys(c) {
                if next == Some('\u{09CD}') {
                    let next2 = chars.get(i + 2).copied();
                    if next2 == Some('য') {
                        for path in &mut paths {
                            path.extend(&c_variants[0]);
                            path.push('y');
                        }
                        i += 3;
                        continue;
                    } else if next2 == Some('র') {
                        for path in &mut paths {
                            path.extend(&c_variants[0]);
                            path.push('r');
                        }
                        i += 3;
                        continue;
                    } else if next2 == Some('ব') {
                        for path in &mut paths {
                            path.extend(&c_variants[0]);
                            path.push('b');
                        }
                        i += 3;
                        continue;
                    } else if let Some(n2) = next2 {
                        if c == 'ক' && n2 == 'ষ' {
                            for path in &mut paths {
                                path.extend(&['k', 's', 'h']);
                            }
                            i += 3;
                            continue;
                        } else if c == 'জ' && n2 == 'ঞ' {
                            for path in &mut paths {
                                path.extend(&['g', 'g']);
                            }
                            i += 3;
                            continue;
                        } else {
                            for path in &mut paths {
                                path.extend(&c_variants[0]);
                            }
                            i += 2;
                            continue;
                        }
                    } else {
                        for path in &mut paths {
                            path.extend(&c_variants[0]);
                        }
                        i += 2;
                        continue;
                    }
                }

                if let Some(n) = next {
                    if Self::is_kar_sign(n) {
                        if c_variants.len() > 1 && paths.len() <= 2 {
                            let mut alt_paths = Vec::with_capacity(paths.len() * c_variants.len());
                            for p in &paths {
                                for v in &c_variants {
                                    let mut p_copy = p.clone();
                                    p_copy.extend(v);
                                    alt_paths.push(p_copy);
                                }
                            }
                            paths = alt_paths;
                        } else {
                            for path in &mut paths {
                                path.extend(&c_variants[0]);
                            }
                        }
                        i += 1;
                        continue;
                    }
                }

                let is_followed_by_consonant = next.map_or(false, |nc| Self::is_bengali_consonant(nc));
                if is_followed_by_consonant && paths.len() < 4 {
                    let mut alt_paths = Vec::with_capacity(paths.len() * 2);
                    for p in &paths {
                        for v in &c_variants {
                            let mut p1 = p.clone();
                            p1.extend(v);
                            p1.push('o');
                            alt_paths.push(p1);

                            let mut p2 = p.clone();
                            p2.extend(v);
                            alt_paths.push(p2);
                        }
                    }
                    paths = alt_paths;
                } else if c_variants.len() > 1 && paths.len() <= 2 {
                    let mut alt_paths = Vec::with_capacity(paths.len() * c_variants.len());
                    for p in &paths {
                        for v in &c_variants {
                            let mut p_copy = p.clone();
                            p_copy.extend(v);
                            alt_paths.push(p_copy);
                        }
                    }
                    paths = alt_paths;
                } else {
                    for path in &mut paths {
                        path.extend(&c_variants[0]);
                    }
                }
                i += 1;
                continue;
            }

            match c {
                'ং' => {
                    for path in &mut paths {
                        path.extend(&['n', 'g']);
                    }
                }
                'ঃ' => {
                    for path in &mut paths {
                        path.push('h');
                    }
                }
                'ৎ' => {
                    for path in &mut paths {
                        path.push('t');
                    }
                }
                _ => {}
            }
            i += 1;
        }

        // If word ends in a consonant (without hasanta), also generate alternate path with 'o'
        let last_char = *chars.last().unwrap();
        let mut final_paths = paths.clone();
        if Self::is_bengali_consonant(last_char) && chars.get(chars.len().saturating_sub(2)) != Some(&'\u{09CD}') {
            for p in &paths {
                if final_paths.len() >= 8 {
                    break;
                }
                let mut with_o = p.clone();
                with_o.push('o');
                final_paths.push(with_o);
            }
        } else if last_char == '\u{09CB}' { // ো-কার
            for p in &paths {
                if final_paths.len() >= 8 {
                    break;
                }
                if p.last() == Some(&'o') && p.len() > 2 {
                    let without_o = p[..p.len() - 1].to_vec();
                    final_paths.push(without_o);
                }
            }
        }

        let mut unique: Vec<Vec<char>> = Vec::new();
        for p in final_paths {
            if p.len() >= 2 && !unique.contains(&p) {
                unique.push(p);
            }
        }
        unique
    }

    /// Suggests phonetic transliteration alternatives by exploring common
    /// lowercase/uppercase and phonetic confusion points:
    /// ত|ট (t<->T), ে|া (e<->a), জ|য (j<->z), ন|ণ (n<->N), etc.
    pub fn suggest_transliterations(input: &str) -> Vec<String> {
        Self::order_word_initial_ri(input, Self::suggest_transliterations_mode(input, false))
    }

    pub fn suggest_transliterations_avro(input: &str) -> Vec<String> {
        Self::suggest_transliterations_mode(input, true)
    }

    pub fn suggest_transliterations_mode(input: &str, is_avro: bool) -> Vec<String> {
        if input.is_empty() {
            return Vec::new();
        }

        let canonical = Self::convert_mode(input, is_avro);
        let mut results = Vec::new();
        if !canonical.is_empty() {
            results.push(canonical.clone());
        }

        let chars: Vec<char> = input.chars().collect();
        let len = chars.len();
        // Hash-based deduplication avoids repeated linear scans as candidates grow.
        let mut seen_results: HashSet<String> = results.iter().cloned().collect();

        let mut push_alt = |alt_input: &str| {
            let translit = Self::convert_mode(alt_input, is_avro);
            if !translit.is_empty() && seen_results.insert(translit.clone()) {
                results.push(translit);
            }
        };

        // "ch" is commonly typed for both চ and ছ in Banglish.
        // Keep the চ interpretation near the front instead of relying on the
        // later, broad combinatorial expansion to discover it.
        for (from, to) in [("ch", "c"), ("Ch", "c"), ("CH", "c")] {
            if input.contains(from) {
                push_alt(&input.replacen(from, to, 1));
            }
        }

        // Put doubled-consonant y-phala alternatives near the front of the strip.
        // Examples: nobbo -> nobyo, ittadi -> ityadi.
        let indexed_chars: Vec<(usize, char)> = input.char_indices().collect();
        for pair in indexed_chars.windows(2) {
            let (second_start, second) = pair[1];
            if pair[0].1 == second && "bcdfgjklmnprst".contains(second) {
                let mut variant = input.to_string();
                variant.replace_range(second_start..second_start + second.len_utf8(), "y");
                push_alt(&variant);
            }
        }

        for pat in ["ou", "Ou", "oU"] {
            if input.contains(pat) {
                push_alt(&input.replace(pat, "OU"));
            }
        }
        for pat in ["oi", "Oi", "oI"] {
            if input.contains(pat) {
                push_alt(&input.replace(pat, "OI"));
            }
        }
        if input.contains("ri") && !input.contains("rri") {
            push_alt(&input.replace("ri", "rri"));
        }

        for i in 0..len {
            let c = chars[i];
            let flipped: &[char] = match c {
                't' => &['T'],
                'T' => &['t'],
                'e' => &['a'],
                'a' => &['e'],
                'j' => &['z'],
                'z' => &['j'],
                'n' => &['N'],
                'N' => &['n'],
                'o' => &['O'],
                'O' => &['o'],
                'd' => &['D'],
                'D' => &['d'],
                's' => &['S'],
                'S' => &['s'],
                'r' => &['R'],
                'R' => &['r'],
                'i' => &['I'],
                'I' => &['i'],
                'u' => &['U'],
                'U' => &['u'],
                _ => &[],
            };

            for &f in flipped {
                let mut alt = chars.clone();
                alt[i] = f;
                let alt_str: String = alt.into_iter().collect();
                push_alt(&alt_str);
            }
        }

        // If 'r' is followed by a consonant, also suggest Reph ('rr' -> র্)
        for i in 0..len {
            if chars[i] == 'r' && i + 1 < len {
                let next = chars[i + 1];
                let is_consonant = match next {
                    'k' | 'g' | 'c' | 'j' | 't' | 'T' | 'd' | 'D' | 'n' | 'N' |
                    'p' | 'f' | 'b' | 'v' | 'm' | 'z' | 's' | 'S' | 'l' | 'h' => true,
                    _ => false,
                };
                if is_consonant {
                    let mut alt = chars.clone();
                    alt.insert(i + 1, 'r');
                    let alt_str: String = alt.into_iter().collect();
                    push_alt(&alt_str);
                }
            }
        }

        for pat in ["ou", "Ou", "oU"] {
            if input.contains(pat) {
                let alt_ou = input.replace(pat, "OU");
                push_alt(&alt_ou);
                if alt_ou.contains('j') {
                    push_alt(&alt_ou.replace('j', "z"));
                }
                if alt_ou.contains('r') {
                    push_alt(&alt_ou.replace('r', "R"));
                }
                if alt_ou.contains("sh") {
                    push_alt(&alt_ou.replace("sh", "Sh"));
                    push_alt(&alt_ou.replace("sh", "s"));
                }
                if alt_ou.contains('s') {
                    push_alt(&alt_ou.replace('s', "Sh"));
                    push_alt(&alt_ou.replace('s', "sh"));
                }
                if alt_ou.contains('u') {
                    push_alt(&alt_ou.replace('u', "U"));
                }
                if alt_ou.contains('o') {
                    push_alt(&alt_ou.replace('o', "O"));
                }
                if alt_ou.contains('n') {
                    push_alt(&alt_ou.replace('n', "N"));
                }
                if alt_ou.contains('t') {
                    push_alt(&alt_ou.replace('t', "T"));
                }
                if alt_ou.contains('d') {
                    push_alt(&alt_ou.replace('d', "D"));
                }
            }
        }
        if input.contains("OU") {
            push_alt(&input.replace("OU", "ou"));
        }

        for pat in ["oi", "Oi", "oI"] {
            if input.contains(pat) {
                let alt_oi = input.replace(pat, "OI");
                push_alt(&alt_oi);
                if alt_oi.contains("sht") {
                    push_alt(&alt_oi.replace("sht", "ShT"));
                }
                if alt_oi.contains("st") {
                    push_alt(&alt_oi.replace("st", "ShT"));
                    push_alt(&alt_oi.replace("st", "ST"));
                }
                if alt_oi.contains("sh") {
                    push_alt(&alt_oi.replace("sh", "s"));
                    push_alt(&alt_oi.replace("sh", "Sh"));
                }
                if alt_oi.contains('s') {
                    push_alt(&alt_oi.replace('s', "sh"));
                    push_alt(&alt_oi.replace('s', "Sh"));
                }
                if alt_oi.contains('j') {
                    push_alt(&alt_oi.replace('j', "z"));
                }
                if alt_oi.contains('n') {
                    push_alt(&alt_oi.replace('n', "N"));
                }
                if alt_oi.contains('t') {
                    push_alt(&alt_oi.replace('t', "T"));
                }
                if alt_oi.contains('d') {
                    push_alt(&alt_oi.replace('d', "D"));
                }
                if alt_oi.contains('i') {
                    push_alt(&alt_oi.replace('i', "I"));
                }
                if alt_oi.contains('o') {
                    push_alt(&alt_oi.replace('o', "O"));
                }
            }
        }
        if input.contains("OI") {
            push_alt(&input.replace("OI", "oi"));
        }

        // ri <-> rri substitution (case-sensitive) for র-ফলা and ঋ-কার
        // e.g. kri -> krri (কৃ), rishi -> rrishi (ঋষি), rin -> rrin (ঋণ), mrit -> mrrit (মৃত)
        if input.contains("ri") && !input.contains("rri") {
            let alt_rri = input.replace("ri", "rri");
            push_alt(&alt_rri);
            if alt_rri.contains("sht") {
                push_alt(&alt_rri.replace("sht", "ShT"));
            }
            if alt_rri.contains("st") {
                push_alt(&alt_rri.replace("st", "ShT"));
                push_alt(&alt_rri.replace("st", "ST"));
            }
            if alt_rri.contains("shn") {
                push_alt(&alt_rri.replace("shn", "ShN"));
            }
            if alt_rri.contains("sn") {
                push_alt(&alt_rri.replace("sn", "ShN"));
            }
            // Combined with n <-> N (e.g. rin -> rriN -> ঋণ)
            if alt_rri.contains('n') {
                push_alt(&alt_rri.replace('n', "N"));
            }
            // Combined with sh <-> Sh (e.g. rishi -> rriShi -> ঋষি)
            if alt_rri.contains("sh") {
                push_alt(&alt_rri.replace("sh", "Sh"));
            }
            if alt_rri.contains('s') {
                push_alt(&alt_rri.replace('s', "Sh"));
            }
            if alt_rri.ends_with('i') && alt_rri.len() > 3 {
                let mut s = alt_rri[..alt_rri.len() - 1].to_string();
                s.push('I');
                push_alt(&s);
            }
            if alt_rri.starts_with('a') {
                let mut s = String::from("o");
                s.push_str(&alt_rri[1..]);
                push_alt(&s);
            }
        }
        if input.contains("rri") {
            push_alt(&input.replace("rri", "ri"));
        }

        // o <-> O variations (both middle of word e.g. jabona -> যাবোনা, and ending e.g. jabo -> যাবো)
        // Also combine with j <-> z (e.g. jabona -> zabOna -> যাবোনা, jabo -> zabO -> যাবো)
        if input.contains('o') {
            let alt_o = input.replace('o', "O");
            push_alt(&alt_o);
            if alt_o.contains('j') {
                push_alt(&alt_o.replace('j', "z"));
            }
            if alt_o.contains('t') {
                push_alt(&alt_o.replace('t', "T"));
            }
            if alt_o.contains('r') {
                push_alt(&alt_o.replace('r', "R"));
            }
            if alt_o.contains("sh") {
                push_alt(&alt_o.replace("sh", "Sh"));
                push_alt(&alt_o.replace("sh", "s"));
            }
            if alt_o.contains('s') {
                push_alt(&alt_o.replace('s', "Sh"));
                push_alt(&alt_o.replace('s', "sh"));
            }
            if alt_o.contains('n') {
                push_alt(&alt_o.replace('n', "N"));
            }
            for i in 0..len {
                if chars[i] == 'o' {
                    let mut single_o_chars = chars.clone();
                    single_o_chars[i] = 'O';
                    let single_o: String = single_o_chars.into_iter().collect();
                    if single_o.contains('j') {
                        push_alt(&single_o.replace('j', "z"));
                    }
                    if single_o.contains('t') {
                        push_alt(&single_o.replace('t', "T"));
                    }
                    if single_o.contains('r') {
                        push_alt(&single_o.replace('r', "R"));
                    }
                    if single_o.contains("sh") {
                        push_alt(&single_o.replace("sh", "Sh"));
                        push_alt(&single_o.replace("sh", "s"));
                    }
                    if single_o.contains('s') {
                        push_alt(&single_o.replace('s', "Sh"));
                        push_alt(&single_o.replace('s', "sh"));
                    }
                }
            }
        }
        if input.contains('O') {
            let alt_small_o = input.replace('O', "o");
            push_alt(&alt_small_o);
            if alt_small_o.contains('j') {
                push_alt(&alt_small_o.replace('j', "z"));
            }
        }


        // Borno +: explore combinations of ambiguous phonetic choices across the
        // complete input word. Keep the original canonical candidate first.
        // This is deliberately bounded so suggestion generation stays fast.
        let token_alternatives: &[(&str, &[&str])] = &[
            // Three-way Borno + choices; TH remains the original spelling for ৎ.
            ("t", &["T", "TH"]), ("T", &["t", "TH"]),
            ("d", &["D"]), ("D", &["d"]),
            ("th", &["Th"]), ("Th", &["th"]),
            ("ch", &["c", "Ch"]), ("Ch", &["ch"]), ("c", &["ch"]),
            ("j", &["z", "jh"]), ("z", &["j"]),
            ("G", &["Gh"]), ("k", &["kh"]), ("ksh", &["Ksh"]), ("aa", &["a"]), ("a", &["o", "oZ"]),
            ("ng", &["Ng"]), ("ny", &["NG", "noy", "nai"]),
            ("Gg", &["gG"]), ("tt", &["TT", "tw"]), ("kt", &["kT"]),
            ("nt", &["nT"]), ("nd", &["nD"]), ("pt", &["pT"]),
            ("dv", &["dw"]), ("dr", &["Dr"]), ("rt", &["rT"]),
            ("rd", &["rD"]), ("rn", &["rN"]), ("tk", &["Taka"]),
            ("hr", &["hor"]), ("hm", &["hum"]), ("kw", &["kO"]),
            ("ee", &["i"]), ("oo", &["U"]), ("ai", &["aI"]),
            ("n", &["N"]), ("N", &["n"]),
            ("g", &["G"]), ("G", &["Gh"]), ("gh", &["Gh"]),
            ("s", &["S", "Sh"]), ("S", &["s"]),
            ("hy", &["hoy"]), ("bhy", &["bhai"]), ("my", &["mai"]),
            ("mr", &["mor"]), ("bd", &["bidi"]), ("bj", &["biji"]), ("hm", &["hum"]), ("hr", &["hor"]),
            ("st", &["sT"]), ("sth", &["st"]), ("str", &["sTr"]),
            ("sht", &["ShT"]), ("shTh", &["ShTh"]), ("shN", &["ShN"]),
            ("tt", &["TT", "tw"]), ("sh", &["Sh", "s"]),
            ("sh", &["Sh", "s"]), ("Sh", &["sh", "S"]),
            ("r", &["R"]), ("R", &["r"]),
            ("a", &["e"]), ("e", &["a"]),
            ("o", &["O"]), ("O", &["o"]),
            ("i", &["I"]), ("I", &["i"]),
            ("u", &["U"]), ("U", &["u"]),
            ("ph", &["f"]), ("f", &["ph"]),
            ("oi", &["oI"]), ("Oi", &["OOi"]), ("ai", &["aI"]),
        ];

        let mut frontier = vec![input.to_string()];
        let mut visited: HashSet<String> = HashSet::new();
        visited.insert(input.to_string());

        // Put important whole-word alternatives ahead of broad expansion.
        for (from, replacements) in [
            ("hy", &["hoy"][..]), ("bhy", &["bhai"][..]), ("my", &["mai"][..]),
            ("mr", &["mor"][..]), ("bd", &["bidi"][..]), ("bj", &["biji"][..]),
            ("ny", &["noy", "nai"][..]), ("kw", &["kO"][..]), ("st", &["sT"][..]),
            ("sth", &["st"][..]), ("str", &["sTr"][..]), ("sht", &["ShT"][..]),
            ("shTh", &["ShTh"][..]), ("shN", &["ShN"][..]), ("tt", &["TT", "tw"][..]),
        ] {
            if input.contains(from) {
                for replacement in replacements {
                    push_alt(&input.replacen(from, replacement, 1));
                }
            }
        }

        for _ in 0..2 {
            // Avoid cloning the frontier on each pass while typing.
            let current_len = frontier.len();
            for candidate_index in 0..current_len {
                let candidate = frontier[candidate_index].clone();
                for (from, replacements) in token_alternatives {
                    for (start, _) in candidate.match_indices(from) {
                        for replacement in *replacements {
                            if frontier.len() >= 96 { break; }
                            let mut variant = candidate.clone();
                            variant.replace_range(start..start + from.len(), replacement);
                            if visited.insert(variant.clone()) {
                                frontier.push(variant);
                            }
                        }
                    }
                    if frontier.len() >= 96 { break; }
                }
                if frontier.len() >= 96 { break; }

                // A doubled consonant can also represent a y-phala spelling:
                // nobbo -> nobyo (নব্ব / নব্য), ittadi -> ityadi (ইত্তাদি / ইত্যাদি).
                let chars: Vec<(usize, char)> = candidate.char_indices().collect();
                for pair in chars.windows(2) {
                    if frontier.len() >= 96 { break; }
                    let (_start, first) = pair[0];
                    let (second_start, second) = pair[1];
                    if first == second && "bcdfgjklmnprst".contains(first) {
                        let mut variant = candidate.clone();
                        variant.replace_range(second_start..second_start + second.len_utf8(), "y");
                        if visited.insert(variant.clone()) {
                            frontier.push(variant);
                        }
                    }
                }
            }
            if frontier.len() >= 96 { break; }
        }

        let mut appended_candidates = 0usize;
        for variant in frontier.into_iter().skip(1) {
            if appended_candidates >= 32 { break; }
            push_alt(&variant);
            appended_candidates += 1;
        }

        results
    }
}

pub struct SwadhinPhoneticTransliterator;

static BORNO_TRANSLITERATOR_INSTANCE: SwadhinPhoneticTransliterator = SwadhinPhoneticTransliterator;

pub fn get_swadhin_transliterator() -> &'static SwadhinPhoneticTransliterator {
    &BORNO_TRANSLITERATOR_INSTANCE
}

impl crate::translit::traits::PhoneticTransliterator for SwadhinPhoneticTransliterator {
    fn id(&self) -> &'static str {
        "bn_swadhin"
    }

    fn target_dict_lang(&self) -> &'static str {
        "bn"
    }

    fn transliterate(&self, input: &str) -> String {
        SwadhinPhonetic::convert(input)
    }

    fn to_phonetic_keys(&self, word: &str) -> Vec<Vec<char>> {
        SwadhinPhonetic::to_phonetic_keys(word)
    }

    fn proximity(&self) -> Option<&'static crate::dictionary::proximity::KeyProximity> {
        Some(crate::dictionary::proximity::KeyProximity::borno_phonetic_cached())
    }
}

pub struct AvroPhoneticTransliterator;

static AVRO_TRANSLITERATOR_INSTANCE: AvroPhoneticTransliterator = AvroPhoneticTransliterator;

pub fn get_avro_transliterator() -> &'static AvroPhoneticTransliterator {
    &AVRO_TRANSLITERATOR_INSTANCE
}

impl crate::translit::traits::PhoneticTransliterator for AvroPhoneticTransliterator {
    fn id(&self) -> &'static str {
        "bn_avro"
    }

    fn target_dict_lang(&self) -> &'static str {
        "bn"
    }

    fn transliterate(&self, input: &str) -> String {
        SwadhinPhonetic::convert_avro(input)
    }

    fn to_phonetic_keys(&self, word: &str) -> Vec<Vec<char>> {
        SwadhinPhonetic::to_phonetic_keys(word)
    }

    fn proximity(&self) -> Option<&'static crate::dictionary::proximity::KeyProximity> {
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_borno_conversions() {
        assert_eq!(SwadhinPhonetic::convert("ami"), "আমি");
        assert_eq!(SwadhinPhonetic::convert("bhalO"), "ভালো");
        assert_eq!(SwadhinPhonetic::convert("bhalo"), "ভাল");
        assert_eq!(SwadhinPhonetic::convert("kemon"), "কেমন");
        assert_eq!(SwadhinPhonetic::convert("dhonyobad"), "ধন্যবাদ");
        assert_eq!(SwadhinPhonetic::convert("dhonnobad"), "ধন্নবাদ");
        assert_eq!(SwadhinPhonetic::convert("bangla"), "বাংলা");
        assert_eq!(SwadhinPhonetic::convert("sobai"), "সবাই");
        assert_eq!(SwadhinPhonetic::convert("shanti"), "শান্তি");

        // Borno vs Avro phonetic rules
        assert_eq!(SwadhinPhonetic::convert("mia"), "মিআ");
        assert_eq!(SwadhinPhonetic::convert("vaia"), "ভাইয়া");
        assert_eq!(SwadhinPhonetic::convert("mia vaia"), "মিআ ভাইয়া");
        assert_eq!(SwadhinPhonetic::convert("mua"), "মুআ");
        assert_eq!(SwadhinPhonetic::convert("aa"), "আআ");
        assert_eq!(SwadhinPhonetic::convert("ia"), "ইআ");
        assert_eq!(SwadhinPhonetic::convert("ka ba"), "কা বা");
    }

    #[test]
    fn test_conjunct_and_hasanta() {
        assert_eq!(SwadhinPhonetic::convert("shanto"), "শান্ত");
        assert_eq!(SwadhinPhonetic::convert("kkhoma"), "ক্ষমা");
        assert_eq!(SwadhinPhonetic::convert("jNGan"), "জ্ঞান");
        assert_eq!(SwadhinPhonetic::convert("sth"), "স্থ");
        assert_eq!(SwadhinPhonetic::convert("sthan"), "স্থান");
        assert_eq!(SwadhinPhonetic::convert("sthiti"), "স্থিতি");
        assert_eq!(SwadhinPhonetic::convert("sTeson"), "স্টেসন");
        assert_eq!(SwadhinPhonetic::convert("sTeshon"), "স্টেশন");
        assert_eq!(SwadhinPhonetic::convert("ShTh"), "ষ্ঠ");
        assert_eq!(SwadhinPhonetic::convert("hN"), "হ্ণ");
        assert_eq!(SwadhinPhonetic::convert("hn"), "হ্ন");
        assert_eq!(SwadhinPhonetic::convert("hm"), "হ্ম");
        assert_eq!(SwadhinPhonetic::convert("hl"), "হ্ল");
        assert_eq!(SwadhinPhonetic::convert("mth"), "ম্থ");
        assert_eq!(SwadhinPhonetic::convert("mbh"), "ম্ভ");
        assert_eq!(SwadhinPhonetic::convert("ddh"), "দ্ধ");
        assert_eq!(SwadhinPhonetic::convert("sph"), "স্ফ");
        assert_eq!(SwadhinPhonetic::convert("skh"), "স্খ");
    }

    #[test]
    fn test_to_phonetic_keys() {
        let ami_keys = SwadhinPhonetic::to_phonetic_keys("আমি");
        assert_eq!(ami_keys, vec![vec!['a', 'm', 'i']]);

        let amader_keys = SwadhinPhonetic::to_phonetic_keys("আমাদের");
        assert!(amader_keys.contains(&vec!['a', 'm', 'a', 'd', 'e', 'r']));

        let tumi_keys = SwadhinPhonetic::to_phonetic_keys("তুমি");
        assert_eq!(tumi_keys, vec![vec!['t', 'u', 'm', 'i']]);

        let bhalo_keys = SwadhinPhonetic::to_phonetic_keys("ভালো");
        assert!(bhalo_keys.contains(&vec!['b', 'h', 'a', 'l', 'o']));
        assert!(bhalo_keys.contains(&vec!['v', 'a', 'l', 'o']));

        let kemon_keys = SwadhinPhonetic::to_phonetic_keys("কেমন");
        assert!(kemon_keys.contains(&vec!['k', 'e', 'm', 'o', 'n']));

        let dhonyobad_keys = SwadhinPhonetic::to_phonetic_keys("ধন্যবাদ");
        assert!(dhonyobad_keys.contains(&vec!['d', 'h', 'o', 'n', 'y', 'b', 'a', 'd'])
            || dhonyobad_keys.contains(&vec!['d', 'h', 'o', 'n', 'y', 'o', 'b', 'a', 'd'])
            || dhonyobad_keys.contains(&vec!['d', 'h', 'n', 'y', 'b', 'a', 'd']));

        let bangla_keys = SwadhinPhonetic::to_phonetic_keys("বাংলা");
        assert!(bangla_keys.contains(&vec!['b', 'a', 'n', 'g', 'l', 'a']));
    }

    #[test]
    fn test_suggest_transliterations() {
        // "ch" should offer both ছ and চ interpretations.
        let ch_sugs = SwadhinPhonetic::suggest_transliterations("chobi");
        assert!(ch_sugs.contains(&"ছবি".to_string()));
        assert!(ch_sugs.contains(&"চবি".to_string()));

        // Tumi (uppercase T) should suggest "তুমি" (lowercase t)
        let tumi_sugs = SwadhinPhonetic::suggest_transliterations("Tumi");
        assert!(tumi_sugs.contains(&"টুমি".to_string()));
        assert!(tumi_sugs.contains(&"তুমি".to_string()));

        // jabO should suggest "যাবো" (zabO)
        let jabo_sugs = SwadhinPhonetic::suggest_transliterations("jabO");
        assert!(jabo_sugs.contains(&"জাবো".to_string()));
        assert!(jabo_sugs.contains(&"যাবো".to_string()));

        // karon should suggest "কারণ" (karoN)
        let karon_sugs = SwadhinPhonetic::suggest_transliterations("karon");
        assert!(karon_sugs.contains(&"কারন".to_string()));
        assert!(karon_sugs.contains(&"কারণ".to_string()));

        // dekha should suggest "দাখা" (dakha)
        let dekha_sugs = SwadhinPhonetic::suggest_transliterations("dekha");
        assert!(dekha_sugs.contains(&"দেখা".to_string()));
        assert!(dekha_sugs.contains(&"দাখা".to_string()));

        // jabo (all lowercase) should suggest both "যাব" and "যাবো"
        let jabo_lower = SwadhinPhonetic::suggest_transliterations("jabo");
        assert!(jabo_lower.contains(&"যাব".to_string()));
        assert!(jabo_lower.contains(&"যাবো".to_string()));

        // kormo should suggest "কর্ম" via Reph substitution
        let kormo_sugs = SwadhinPhonetic::suggest_transliterations("kormo");
        assert!(kormo_sugs.contains(&"কর্ম".to_string()));

        // jabona should suggest "যাবোনা"
        let jabona_sugs = SwadhinPhonetic::suggest_transliterations("jabona");
        assert!(jabona_sugs.contains(&"যাবোনা".to_string()), "Expected 'যাবোনা' in suggestions for 'jabona': {:?}", jabona_sugs);

        // kri should suggest "কৃ" (ঋ-kar)
        let kri_sugs = SwadhinPhonetic::suggest_transliterations("kri");
        assert!(kri_sugs.contains(&"কৃ".to_string()), "Expected 'কৃ' in suggestions for 'kri': {:?}", kri_sugs);

        // rishi should suggest "ঋষি"
        let rishi_sugs = SwadhinPhonetic::suggest_transliterations("rishi");
        assert!(rishi_sugs.contains(&"ঋষি".to_string()), "Expected 'ঋষি' in suggestions for 'rishi': {:?}", rishi_sugs);

        // rin should suggest "ঋণ"
        let rin_sugs = SwadhinPhonetic::suggest_transliterations("rin");
        assert!(rin_sugs.contains(&"ঋণ".to_string()), "Expected 'ঋণ' in suggestions for 'rin': {:?}", rin_sugs);

        // mrit should suggest "মৃত"
        let mrit_sugs = SwadhinPhonetic::suggest_transliterations("mrit");
        assert!(mrit_sugs.contains(&"মৃত".to_string()), "Expected 'মৃত' in suggestions for 'mrit': {:?}", mrit_sugs);

        // krri should suggest "ক্রি" (র ফলা and ি-kar)
        let krri_sugs = SwadhinPhonetic::suggest_transliterations("krri");
        assert!(krri_sugs.contains(&"ক্রি".to_string()), "Expected 'ক্রি' in suggestions for 'krri': {:?}", krri_sugs);

        let nouka_sugs = SwadhinPhonetic::suggest_transliterations("nouka");
        assert!(nouka_sugs.contains(&"নৌকা".to_string()), "Expected 'নৌকা' in suggestions for 'nouka': {:?}", nouka_sugs);

        let boikal_sugs = SwadhinPhonetic::suggest_transliterations("boikal");
        assert!(boikal_sugs.contains(&"বৈকাল".to_string()), "Expected 'বৈকাল' in suggestions for 'boikal': {:?}", boikal_sugs);

        let toiri_sugs = SwadhinPhonetic::suggest_transliterations("toiri");
        assert!(toiri_sugs.contains(&"তৈরি".to_string()), "Expected 'তৈরি' in suggestions for 'toiri': {:?}", toiri_sugs);

        let oushodh_sugs = SwadhinPhonetic::suggest_transliterations("oushodh");
        assert!(oushodh_sugs.contains(&"ঔষধ".to_string()), "Expected 'ঔষধ' in suggestions for 'oushodh': {:?}", oushodh_sugs);

        let joubon_sugs = SwadhinPhonetic::suggest_transliterations("joubon");
        assert!(joubon_sugs.contains(&"যৌবন".to_string()), "Expected 'যৌবন' in suggestions for 'joubon': {:?}", joubon_sugs);

        let dour_sugs = SwadhinPhonetic::suggest_transliterations("dour");
        assert!(dour_sugs.contains(&"দৌড়".to_string()), "Expected 'দৌড়' in suggestions for 'dour': {:?}", dour_sugs);

        let brishti_sugs = SwadhinPhonetic::suggest_transliterations("brishti");
        assert!(brishti_sugs.contains(&"বৃষ্টি".to_string()), "Expected 'বৃষ্টি' in suggestions for 'brishti': {:?}", brishti_sugs);

        let prithibi_sugs = SwadhinPhonetic::suggest_transliterations("prithibi");
        assert!(prithibi_sugs.contains(&"পৃথিবী".to_string()), "Expected 'পৃথিবী' in suggestions for 'prithibi': {:?}", prithibi_sugs);

        let proyojon_sugs = SwadhinPhonetic::suggest_transliterations("proyojon");
        assert!(proyojon_sugs.contains(&"প্রয়োজন".to_string()), "Expected 'প্রয়োজন' in suggestions for 'proyojon': {:?}", proyojon_sugs);

        let nobbo_sugs = SwadhinPhonetic::suggest_transliterations("nobbo");
        assert!(nobbo_sugs.contains(&"নব্ব".to_string()), "Missing canonical নব্ব: {:?}", nobbo_sugs);
        assert!(nobbo_sugs.contains(&"নব্য".to_string()), "Missing y-phala alternative নব্য: {:?}", nobbo_sugs);

        let ittadi_sugs = SwadhinPhonetic::suggest_transliterations("ittadi");
        assert!(ittadi_sugs.contains(&"ইত্তাদি".to_string()), "Missing canonical ইত্তাদি: {:?}", ittadi_sugs);
        assert!(ittadi_sugs.contains(&"ইত্যাদি".to_string()), "Missing y-phala alternative ইত্যাদি: {:?}", ittadi_sugs);

        let j_sugs = SwadhinPhonetic::suggest_transliterations("j");
        assert!(j_sugs.contains(&"য".to_string()), "Missing য: {:?}", j_sugs);
        assert!(j_sugs.contains(&"জ".to_string()), "Missing জ: {:?}", j_sugs);
        assert!(j_sugs.contains(&"ঝ".to_string()), "Missing ঝ: {:?}", j_sugs);

        let s_sugs = SwadhinPhonetic::suggest_transliterations("s");
        assert!(s_sugs.contains(&"স".to_string()), "Missing স: {:?}", s_sugs);
        assert!(s_sugs.contains(&"শ".to_string()), "Missing শ: {:?}", s_sugs);
        assert!(s_sugs.contains(&"ষ".to_string()), "Missing ষ: {:?}", s_sugs);

        let t_sugs = SwadhinPhonetic::suggest_transliterations("t");
        assert!(t_sugs.contains(&"ত".to_string()), "Missing ত: {:?}", t_sugs);
        assert!(t_sugs.contains(&"ট".to_string()), "Missing ট: {:?}", t_sugs);
        assert!(t_sugs.contains(&"ৎ".to_string()), "Missing ৎ: {:?}", t_sugs);

        let upper_t_sugs = SwadhinPhonetic::suggest_transliterations("T");
        assert!(upper_t_sugs.contains(&"ট".to_string()), "Missing ট: {:?}", upper_t_sugs);
        assert!(upper_t_sugs.contains(&"ত".to_string()), "Missing ত: {:?}", upper_t_sugs);
        assert!(upper_t_sugs.contains(&"ৎ".to_string()), "Missing ৎ: {:?}", upper_t_sugs);

        let hy_sugs = SwadhinPhonetic::suggest_transliterations("hy");
        assert!(hy_sugs.contains(&"হ্য".to_string()), "Missing হ্য: {:?}", hy_sugs);
        assert!(hy_sugs.contains(&"হয়".to_string()), "Missing হয়: {:?}", hy_sugs);

        let ng_sugs = SwadhinPhonetic::suggest_transliterations("ng");
        assert!(ng_sugs.contains(&"ং".to_string()), "Missing ং: {:?}", ng_sugs);
        assert!(ng_sugs.contains(&"ঙ".to_string()), "Missing ঙ: {:?}", ng_sugs);

        let ny_sugs = SwadhinPhonetic::suggest_transliterations("ny");
        assert!(ny_sugs.contains(&"ঞ".to_string()), "Missing ঞ: {:?}", ny_sugs);

        assert_eq!(SwadhinPhonetic::convert("kO"), "কও");

        let kw_sugs = SwadhinPhonetic::suggest_transliterations("kw");
        assert!(kw_sugs.contains(&"ক্ব".to_string()), "Missing ক্ব: {:?}", kw_sugs);
        assert!(kw_sugs.contains(&"কও".to_string()), "Missing কও: {:?}", kw_sugs);

        let o_sugs = SwadhinPhonetic::suggest_transliterations("o");
        assert!(o_sugs.contains(&"অ".to_string()), "Missing অ: {:?}", o_sugs);
        assert!(o_sugs.contains(&"ও".to_string()), "Missing ও: {:?}", o_sugs);

        let oi_sugs = SwadhinPhonetic::suggest_transliterations("oi");
        assert!(oi_sugs.contains(&"ঐ".to_string()), "Missing ঐ: {:?}", oi_sugs);

        // Direct Bengali diacritics / characters within transliteration input: ৎ, ঁ, ঃ
        assert_eq!(SwadhinPhonetic::convert("caঁd"), "চাঁদ");
        assert_eq!(SwadhinPhonetic::convert("uৎsob"), "উৎসব");
        assert_eq!(SwadhinPhonetic::convert("duঃkho"), "দুঃখ");
        assert_eq!(SwadhinPhonetic::convert("hoThaৎ"), "হঠাৎ");
    }

    #[test]
    fn test_avro_conversions() {
        assert_eq!(SwadhinPhonetic::convert_avro("ami"), "আমি");
        assert_eq!(SwadhinPhonetic::convert_avro("bhalO"), "ভালো");

        // Avro vowel-after-vowel rules
        assert_eq!(SwadhinPhonetic::convert_avro("mia"), "মিয়া");
        assert_eq!(SwadhinPhonetic::convert_avro("vaia"), "ভাইয়া");
        assert_eq!(SwadhinPhonetic::convert_avro("mia vaia"), "মিয়া ভাইয়া");
        assert_eq!(SwadhinPhonetic::convert_avro("mua"), "মুয়া");
        assert_eq!(SwadhinPhonetic::convert_avro("aa"), "আআ");
        assert_eq!(SwadhinPhonetic::convert_avro("ia"), "ইয়া");
        assert_eq!(SwadhinPhonetic::convert_avro("ka ba"), "কা বা");

        // Avro specific: 'cb' and 'qq' for chandrabindu
        assert_eq!(SwadhinPhonetic::convert_avro("cacbd"), "চাঁদ");
        assert_eq!(SwadhinPhonetic::convert_avro("caqqd"), "চাঁদ");

        // Avro specific: 'HH' for bishorgo
        assert_eq!(SwadhinPhonetic::convert_avro("duHHkho"), "দুঃখ");

        // Avro specific: 'hs' for hasanta
        assert_eq!(SwadhinPhonetic::convert_avro("mhs"), "ম্");

        // Capital 'A' in Avro is vowel, NOT chandrabindu
        assert_ne!(SwadhinPhonetic::convert_avro("caAd"), "চাঁদ");
        // In Borno, capital 'A' after consonant is chandrabindu
        assert_eq!(SwadhinPhonetic::convert("caAd"), "চাঁদ");
    }
}
