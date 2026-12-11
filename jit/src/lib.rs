
use iced_x86::{
    Decoder,
    DecoderOptions,
    Formatter,
    IntelFormatter,
    Mnemonic,
    OpKind,
    Register,
};

pub fn decode_x64(code: &[u8]) -> Vec<String> {
    let mut decoder =
        Decoder::with_ip(64, code, 0, DecoderOptions::NONE);

    let mut formatter = IntelFormatter::new();
    let mut result = Vec::new();

    while decoder.can_decode() {
        let instruction = decoder.decode();
        let mut text = String::new();

        formatter.format(&instruction, &mut text);
        result.push(text);
    }

    result
}

// Первый экспериментальный переводчик x86-64 -> ARM64.
pub fn translate_x64(code: &[u8]) -> Result<Vec<u32>, String> {
    let mut decoder =
        Decoder::with_ip(64, code, 0, DecoderOptions::NONE);

    let mut arm64 = Vec::new();

    while decoder.can_decode() {
        let instruction = decoder.decode();

        if instruction.is_invalid() {
            return Err("Некорректная x86-64 инструкция".into());
        }

        match instruction.mnemonic() {
            Mnemonic::Mov
                if instruction.op0_register() == Register::EAX
                    && instruction.op1_kind() == OpKind::Immediate32 =>
            {
                let value = instruction.immediate32();

                let low = (value & 0xFFFF) as u32;
                let high = (value >> 16) as u32;

                // MOVZ W0, #low
                arm64.push(0x52800000 | (low << 5));

                if high != 0 {
                    // MOVK W0, #high, LSL #16
                    arm64.push(0x72A00000 | (high << 5));
                }
            }

            Mnemonic::Ret => {
                // RET
                arm64.push(0xD65F03C0);
            }

            _ => {
                return Err(format!(
                    "Пока не поддерживается инструкция: {:?}",
                    instruction.mnemonic()
                ));
            }
        }
    }

    Ok(arm64)
}
