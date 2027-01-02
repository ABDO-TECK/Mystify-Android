//! Offline Latin romanization for Hindi and 9 major Indic scripts (upstream Mystify v0.10.6):
//! Devanagari, Bengali/Assamese, Gurmukhi, Gujarati, Odia, Tamil, Telugu, Kannada, and Malayalam.

/// Returns `true` when `c` belongs to one of the 9 supported Indic Unicode blocks.
pub fn is_indic_char(c: char) -> bool {
    matches!(
        c,
        '\u{0900}'..='\u{097F}' // Devanagari
        | '\u{0980}'..='\u{09FF}' // Bengali / Assamese
        | '\u{0A00}'..='\u{0A7F}' // Gurmukhi (Punjabi)
        | '\u{0A80}'..='\u{0AFF}' // Gujarati
        | '\u{0B00}'..='\u{0B7F}' // Odia
        | '\u{0B80}'..='\u{0BFF}' // Tamil
        | '\u{0C00}'..='\u{0C7F}' // Telugu
        | '\u{0C80}'..='\u{0CFF}' // Kannada
        | '\u{0D00}'..='\u{0D7F}' // Malayalam
    )
}

/// Returns the Unicode block base offset (`0x0900`, `0x0980`, ..., `0x0D00`) for an Indic char.
fn indic_block_base(c: char) -> Option<(u32, u32)> {
    let cp = c as u32;
    if (0x0900..=0x0D7F).contains(&cp) {
        let base = cp & !0x7F;
        Some((base, cp - base))
    } else {
        None
    }
}

fn vowel_independent(offset: u32) -> Option<&'static str> {
    Some(match offset {
        0x04 => "a",
        0x05 => "a",
        0x06 => "aa",
        0x07 => "i",
        0x08 => "ii",
        0x09 => "u",
        0x0A => "uu",
        0x0B => "ri",
        0x0C => "l",
        0x0D => "e",
        0x0E => "e",
        0x0F => "e",
        0x10 => "ai",
        0x11 => "o",
        0x12 => "o",
        0x13 => "o",
        0x14 => "au",
        _ => return None,
    })
}

fn vowel_sign(offset: u32) -> Option<&'static str> {
    Some(match offset {
        0x3E => "aa",
        0x3F => "i",
        0x40 => "ii",
        0x41 => "u",
        0x42 => "uu",
        0x43 => "ri",
        0x44 => "rii",
        0x45 => "e",
        0x46 => "e",
        0x47 => "e",
        0x48 => "ai",
        0x49 => "o",
        0x4A => "o",
        0x4B => "o",
        0x4C => "au",
        _ => return None,
    })
}

fn consonant(base: u32, offset: u32) -> Option<&'static str> {
    Some(match offset {
        0x15 => "k",
        0x16 => "kh",
        0x17 => "g",
        0x18 => "gh",
        0x19 => "ng",
        0x1A => "ch",
        0x1B => "chh",
        0x1C => "j",
        0x1D => "jh",
        0x1E => "ny",
        0x1F => "t",
        0x20 => "th",
        0x21 => "d",
        0x22 => "dh",
        0x23 => "n",
        0x24 => "t",
        0x25 => "th",
        0x26 => "d",
        0x27 => "dh",
        0x28 => "n",
        0x29 => "n",
        0x2A => "p",
        0x2B => "ph",
        0x2C => "b",
        0x2D => "bh",
        0x2E => "m",
        0x2F => "y",
        0x30 => "r",
        0x31 => "r",
        0x32 => "l",
        0x33 => "l",
        0x34 => "zh",
        0x35 => "v",
        0x36 => "sh",
        0x37 => "sh",
        0x38 => "s",
        0x39 => "h",
        0x58 => "q",
        0x59 => "kh",
        0x5A => "gh",
        0x5B => "z",
        0x5C => "r",
        0x5D => "rh",
        0x5E => "f",
        0x5F => "y",
        0x79 if base == 0x0900 => "zh",
        0x7A if base == 0x0900 => "y",
        _ => return None,
    })
}

fn digit(offset: u32) -> Option<char> {
    if (0x66..=0x6F).contains(&offset) {
        char::from_u32(b'0' as u32 + (offset - 0x66))
    } else {
        None
    }
}

/// Converts a line containing Indic script characters into readable Latin romanization,
/// preserving non-Indic segments (English words, punctuation, spaces) untouched.
pub fn romanize(line: &str) -> String {
    let chars: Vec<char> = line.chars().collect();
    let mut out = String::with_capacity(line.len());
    let mut i = 0usize;
    let len = chars.len();

    while i < len {
        let ch = chars[i];
        let Some((base, offset)) = indic_block_base(ch) else {
            out.push(ch);
            i += 1;
            continue;
        };

        if let Some(d) = digit(offset) {
            out.push(d);
            i += 1;
            continue;
        }

        // Chandrabindu / Anusvara / Visarga
        match offset {
            0x01 | 0x02 => {
                out.push('n');
                i += 1;
                continue;
            }
            0x03 => {
                out.push('h');
                i += 1;
                continue;
            }
            0x64 => {
                out.push('.');
                i += 1;
                continue;
            }
            0x65 => {
                out.push_str("..");
                i += 1;
                continue;
            }
            0x3C | 0x4D | 0x70 => {
                // Standalone nukta/virama/abbreviation sign
                i += 1;
                continue;
            }
            _ => {}
        }

        if let Some(v) = vowel_independent(offset) {
            out.push_str(v);
            i += 1;
            continue;
        }

        if let Some(mut cons) = consonant(base, offset) {
            i += 1;
            // Optional nukta modifier shifts consonant sound for borrowed Urdu/English words
            if i < len {
                if let Some((nb, no)) = indic_block_base(chars[i]) {
                    if nb == base && no == 0x3C {
                        cons = match cons {
                            "k" => "q",
                            "kh" => "kh",
                            "g" => "gh",
                            "j" => "z",
                            "d" => "r",
                            "dh" => "rh",
                            "ph" => "f",
                            _ => cons,
                        };
                        i += 1;
                    }
                }
            }
            out.push_str(cons);

            // Inspect following dependent matra or virama (halant)
            let mut has_explicit_vowel_or_virama = false;
            if i < len {
                if let Some((nb, no)) = indic_block_base(chars[i]) {
                    if nb == base {
                        if no == 0x4D {
                            // Virama suppresses the inherent vowel 'a'
                            has_explicit_vowel_or_virama = true;
                            i += 1;
                        } else if let Some(vs) = vowel_sign(no) {
                            out.push_str(vs);
                            has_explicit_vowel_or_virama = true;
                            i += 1;
                        }
                    }
                }
            }

            if !has_explicit_vowel_or_virama {
                // Basic schwa deletion at word ends in Devanagari/Gujarati/Gurmukhi/Bengali
                let is_word_end = i >= len || indic_block_base(chars[i]).is_none();
                let keep_end_vowel = matches!(base, 0x0B80 | 0x0C00 | 0x0C80 | 0x0D00);
                if !is_word_end || keep_end_vowel {
                    out.push('a');
                }
            }
            continue;
        }

        if let Some(vs) = vowel_sign(offset) {
            out.push_str(vs);
            i += 1;
            continue;
        }

        // Preserve unknown symbols cleanly
        i += 1;
    }

    out.trim().to_string()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn romanizes_major_indic_scripts() {
        assert!(is_indic_char('न'));
        assert!(is_indic_char('ਤ'));
        assert!(is_indic_char('অ'));
        assert!(is_indic_char('அ'));
        assert!(is_indic_char('అ'));
        assert!(!is_indic_char('A'));

        let hi = romanize("नमस्ते दुनिया");
        assert!(!hi.is_empty() && hi.is_ascii(), "hi={hi}");
        assert!(hi.contains("namaste"), "hi={hi}");

        let pa = romanize("ਪੰਜਾਬ");
        assert!(!pa.is_empty() && pa.is_ascii(), "pa={pa}");

        let bn = romanize("আমি বাংলা");
        assert!(!bn.is_empty() && bn.is_ascii(), "bn={bn}");

        let ta = romanize("வணக்கம்");
        assert!(!ta.is_empty() && ta.is_ascii(), "ta={ta}");

        let te = romanize("నమస్కారం");
        assert!(!te.is_empty() && te.is_ascii(), "te={te}");

        let mixed = romanize("नमस्ते World!");
        assert!(mixed.contains("World!"), "mixed={mixed}");
    }
}
