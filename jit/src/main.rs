
use directexe_jit::{decode_x64, translate_x64};

fn main() {
    // x86-64: mov eax, 42; ret
    let code: [u8; 6] = [
        0xB8, 0x2A, 0x00, 0x00, 0x00,
        0xC3,
    ];

    println!("=== DirectEXE JIT ===");

    println!("\nИсходные x86-64 инструкции:");

    for instruction in decode_x64(&code) {
        println!("  {}", instruction);
    }

    println!("\nСгенерированный ARM64 код:");

    match translate_x64(&code) {
        Ok(instructions) => {
            for instruction in instructions {
                println!("  0x{:08X}", instruction);
            }

            println!("\nПеревод завершён успешно!");
        }
        Err(error) => {
            println!("Ошибка: {}", error);
        }
    }
}
