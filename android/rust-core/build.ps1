$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$bin=(Resolve-Path ../../rust-tools/rustup/toolchains/stable-x86_64-pc-windows-gnu/bin).Path
$ld="$bin/../lib/rustlib/x86_64-pc-windows-gnu/bin/rust-lld.exe"
foreach($abi in 'arm64-v8a','armeabi-v7a'){
 $target=if($abi -eq 'arm64-v8a'){'aarch64-linux-android'}else{'armv7-linux-androideabi'}
 $dir="../TMessagesProj_App/src/main/jniLibs/$abi"
 New-Item -ItemType Directory -Force $dir | Out-Null
 & "$bin/rustc.exe" --edition=2021 --target $target -C panic=abort -C opt-level=3 -C relocation-model=pic --emit=obj --crate-type=lib lib.rs -o "$abi.o"
 if($LASTEXITCODE){throw "rustc failed"}
 & $ld -flavor gnu -shared -z max-page-size=16384 -z relro -z now --no-undefined --gc-sections -soname libccore.so -s "$abi.o" -o "$dir/libccore.so"
 if($LASTEXITCODE){throw "link failed"}
}
