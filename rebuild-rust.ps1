# Run from the prepared Android checkout. Use the same rustc version for binary comparison.
$ErrorActionPreference="Stop"
$root=(Get-Location).Path
if (!(Test-Path rust-core/lib.rs)) {throw 'Expected prepared checkout'}
$meta=Get-Content "$PSScriptRoot/release.json" -Raw | ConvertFrom-Json
$bin=$env:CC_RUST_BIN
if(!$bin){$bin=Split-Path (rustup which rustc)}
$ld=Join-Path $bin '../lib/rustlib/x86_64-pc-windows-gnu/bin/rust-lld.exe'
Push-Location rust-core
try {
 foreach($abi in 'arm64-v8a','armeabi-v7a'){
  $target=if($abi -eq 'arm64-v8a'){'aarch64-linux-android'}else{'armv7-linux-androideabi'}
  $dir="../TMessagesProj_App/src/main/jniLibs/$abi"
  New-Item -ItemType Directory -Force $dir | Out-Null
  & "$bin/rustc.exe" --edition=2021 --target $target -C panic=abort -C opt-level=3 -C relocation-model=pic --emit=obj --crate-type=lib lib.rs -o "$abi.o"
  if($LASTEXITCODE){throw "rustc failed"}
  & $ld -flavor gnu -shared -z max-page-size=16384 -z relro -z now --no-undefined --gc-sections -soname libccore.so -s "$abi.o" -o "$dir/libccore.so"
  if($LASTEXITCODE){throw "link failed"}
  $key="lib/$abi/libccore.so"
  if((Get-FileHash "$dir/libccore.so").Hash -ne $meta.jni.$key){throw "Different hash for $key. Check rustc and toolchain."}
  Write-Output "OK $key"
 }
} finally { Pop-Location }
