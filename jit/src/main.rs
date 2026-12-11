
use directexe_jit::decode_x64;

fn main() {
    // x86-64: mov eax, 42; ret
    let code: [u8; 6] = [
        0xB8, 0x2A, 0x00, 0x00, 0x00,
        0xC3,
    ];

    let instructions = decode_x64(&code);

    println!("DirectEXE JIT test:");

    for instruction in instructions {
        println!("{}", instruction);
    }
}
