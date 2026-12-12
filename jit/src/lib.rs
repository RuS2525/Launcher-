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

                // MOVZ W0, #low16
                arm64.push(0x52800000 | (low << 5));

                if high != 0 {
                    // MOVK W0, #high16, LSL #16
                    arm64.push(0x72A00000 | (high << 5));
                }
            }

            Mnemonic::Add
                if instruction.op0_register() == Register::EAX
                    && instruction.op1_kind() == OpKind::Immediate32 =>
            {
                let value = instruction.immediate32();

                if value > 4095 {
                    return Err(
                        "Для ADD пока поддерживается только число от 0 до 4095".into()
                    );
                }

                // ADD W0, W0, #imm12
                arm64.push(0x11000000 | (value << 10));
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

// C ABI for future JNI integration.
#[no_mangle]
pub unsafe extern "C" fn directexe_translate_x64(
    code: *const u8,
    code_len: usize,
    output: *mut u32,
    output_capacity: usize,
) -> isize {
    if code.is_null() || output.is_null() {
        return -1;
    }

    let input = std::slice::from_raw_parts(code, code_len);

    let translated = match translate_x64(input) {
        Ok(result) => result,
        Err(_) => return -1,
    };

    if translated.len() > output_capacity {
        return -2;
    }

    std::ptr::copy_nonoverlapping(
        translated.as_ptr(),
        output,
        translated.len(),
    );

    translated.len() as isize
}

#[cfg(test)]
mod cranelift_tests {
    use cranelift_codegen::{
        Context,
        ir::{types, InstBuilder, Signature},
        isa,
        settings,
    };
    use cranelift_frontend::{
        FunctionBuilder,
        FunctionBuilderContext,
    };

    #[test]
    fn compile_arm64_function() {
        let triple = target_lexicon::Triple::host();

        let flags = settings::Flags::new(settings::builder());

        let isa = isa::lookup(triple)
            .expect("ARM64 ISA lookup failed")
            .finish(flags)
            .expect("ARM64 ISA initialization failed");

        let mut signature =
            Signature::new(isa.default_call_conv());

        signature.returns.push(
            cranelift_codegen::ir::AbiParam::new(types::I32)
        );

        let mut function =
            cranelift_codegen::ir::Function::new();

        function.signature = signature;

        let mut builder_context =
            FunctionBuilderContext::new();

        {
            let mut builder =
                FunctionBuilder::new(
                    &mut function,
                    &mut builder_context,
                );

            let block = builder.create_block();
            builder.switch_to_block(block);

            let value = builder.ins().iconst(types::I32, 42);
            builder.ins().return_(&[value]);

            builder.seal_all_blocks();
            builder.finalize();
        }

        let mut context = Context::for_function(function);

        let compiled = context
            .compile(&*isa, &mut Default::default())
            .expect("Cranelift compilation failed");

        assert!(!compiled.code_buffer().is_empty());
    }
}
