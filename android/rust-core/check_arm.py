import sys,struct,io,zipfile
from pathlib import Path
src=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(src.parent/'rust-tools/verify'))
from elftools.elf.elffile import ELFFile
from unicorn import *
from unicorn.arm_const import *
from unicorn.arm64_const import *
for abi in ['arm64-v8a','armeabi-v7a']:
 data=(src/'TMessagesProj_App/src/main/jniLibs'/abi/'libccore.so').read_bytes()
 if len(sys.argv)>1:
  with zipfile.ZipFile(sys.argv[1]) as apk:
   assert apk.read('lib/'+abi+'/libccore.so')==data
   assert any(b'Llagoon/RustCore;' in apk.read(n) for n in apk.namelist() if n.endswith('.dex'))
 elf=ELFFile(io.BytesIO(data))
 big=elf.elfclass==64
 uc=Uc(UC_ARCH_ARM64 if big else UC_ARCH_ARM,UC_MODE_ARM)
 base=0x100000
 uc.mem_map(base,0x100000)
 for s in elf.iter_segments():
  if s['p_type']=='PT_LOAD':
   assert s['p_align']>=16384
   uc.mem_write(base+s['p_vaddr'],s.data())
 syms={s.name:s['st_value'] for s in elf.get_section_by_name('.dynsym').iter_symbols()}
 sp=base+0xe0000
 stop=base+0xf0000
 if not big:
  uc.reg_write(UC_ARM_REG_C1_C0_2,0xf<<20)
  uc.reg_write(UC_ARM_REG_FPEXC,1<<30)
 def call(name,*args):
  if big:
   if name=='jpegTarget':
    for i,x in enumerate(args[:3]):uc.reg_write(UC_ARM64_REG_X2+i,x)
    uc.reg_write(UC_ARM64_REG_S0,args[3])
    uc.reg_write(UC_ARM64_REG_S1,args[4])
   elif name in ('lens','wave'):
    uc.reg_write(UC_ARM64_REG_S0,args[0])
    if name=='wave':
     uc.reg_write(UC_ARM64_REG_S1,args[1])
     uc.reg_write(UC_ARM64_REG_X2,args[2])
   else:
    for i,x in enumerate(args):uc.reg_write(UC_ARM64_REG_X2+i,x)
   uc.reg_write(UC_ARM64_REG_SP,sp)
   uc.reg_write(UC_ARM64_REG_LR,stop)
  else:
   if name=='device':args=(args[0],0,args[1],0,args[2],0,args[3])
   uc.reg_write(UC_ARM_REG_R2,args[0])
   uc.reg_write(UC_ARM_REG_R3,args[1] if len(args)>1 else 0)
   stack=list(args[2:])+[0]*6
   uc.mem_write(sp,b''.join(struct.pack('<I',x) for x in stack))
   uc.reg_write(UC_ARM_REG_SP,sp)
   uc.reg_write(UC_ARM_REG_LR,stop)
  uc.emu_start(base+syms['Java_lagoon_RustCore_'+name],stop,count=2000)
  assert uc.reg_read(UC_ARM64_REG_PC if big else UC_ARM_REG_PC)==stop
  if name in ('lens','wave'):
   bits=uc.reg_read(UC_ARM64_REG_S0 if big else UC_ARM_REG_R0)
   return struct.unpack('<f',struct.pack('<I',bits))[0]
  if big:return uc.reg_read(UC_ARM64_REG_X0)
  return uc.reg_read(UC_ARM_REG_R0)+((uc.reg_read(UC_ARM_REG_R1)<<32) if name in ('dimensions','jpegTarget') else 0)
 for i,(ram,heap,cpu) in enumerate([(2048,128,2),(4096,256,8),(8192,512,8)]):assert call('device',0,ram,heap,cpu)==i
 assert call('window',0,1,0,20,500)==1
 assert call('window',2,0,7,30,500)==1
 for w,h,t,k,x,y in [(100,50,1,0,100,50),(360,270,0,0,245,184),(360,270,2,1,270,203),(360,270,1,0,281,211),(32,32,1,2,26,26)]:
  got=call('dimensions',w,h,t,k)
  assert got==(x<<32|y),(x,y,got>>32,got&0xffffffff)
 def bits(v):return struct.unpack('<I',struct.pack('<f',v))[0]
 assert call('duration',230)==184
 assert abs(call('lens',bits(.5))-.69375)<1e-5
 assert abs(call('wave',bits(1),bits(0),42)-.36787944)<1e-5
 assert call('wave',bits(0),bits(-3),16)<-.4
 assert call('jpegTarget',1600,1200,2,bits(640),bits(480))==(640<<32|480)
 assert call('jpegTarget',1600,1200,2,bits(640),bits(640))==0
 assert call('jpegTarget',960,1280,2,bits(480),bits(640))==0
 # Fake only JNI buffer accessors. Run the exact native row loop, including
 # the floating-point/stack calling convention of each Android ABI.
 env=base+0x70000
 table=env+0x100
 buf=env+0x1100
 addr=env+0x1200
 cap=env+0x1300
 ptr='<Q' if big else '<I'
 uc.mem_write(env,struct.pack(ptr,table))
 for index,target in [(230,addr),(231,cap)]:
  uc.mem_write(table+index*struct.calcsize(ptr),struct.pack(ptr,target))
 uc.mem_write(buf,struct.pack('<4f',0,100,900,100))
 if big:
  uc.mem_write(addr,struct.pack('<II',0xaa0103e0,0xd65f03c0))
  uc.mem_write(cap,struct.pack('<II',0xd2800200,0xd65f03c0))
  for i,val in enumerate([env,0,buf,2,16,1]):uc.reg_write(UC_ARM64_REG_X0+i,val)
  for i,val in enumerate([0.,3.,0.,.001]):uc.reg_write(UC_ARM64_REG_S0+i,bits(val))
  uc.reg_write(UC_ARM64_REG_SP,sp)
  uc.reg_write(UC_ARM64_REG_LR,stop)
 else:
  uc.mem_write(addr,struct.pack('<II',0xe1a00001,0xe12fff1e))
  uc.mem_write(cap,struct.pack('<III',0xe3a00010,0xe3a01000,0xe12fff1e))
  for i,val in enumerate([env,0,buf,2]):uc.reg_write(UC_ARM_REG_R0+i,val)
  uc.mem_write(sp,struct.pack('<ffiffI',0.,3.,16,0.,.001,1))
  uc.reg_write(UC_ARM_REG_SP,sp)
  uc.reg_write(UC_ARM_REG_LR,stop)
 uc.emu_start(base+syms['Java_lagoon_RustCore_scrollRows'],stop,count=5000)
 assert uc.reg_read(UC_ARM64_REG_PC if big else UC_ARM_REG_PC)==stop
 first,s1,last,s2=struct.unpack('<4f',uc.mem_read(buf,16))
 assert first==0 and s1==0 and 18<last<21 and .4<s2<.46,(first,s1,last,s2)
 print(abi,'ARM JNI checks and scroll batch OK')
