
use iced_x86::{Decoder, DecoderOptions, Formatter, IntelFormatter};

/// Декодирует x86-64 машинный код.
pub fn decode_x64(code: &[u8]) -> Vec<String> {
    let mut decoder = Decoder::with_ip(
        64,
        code,
        0,
        DecoderOptions::NONE,
    );

    let mut formatter = IntelFormatter::new();
    let mut instructions = Vec::new();

    while decoder.can_decode() {
        let instruction = decoder.decode();
        let mut text = String::new();

        formatter.format(&instruction, &mut text);
        instructions.push(text);
    }

    instructions
}
