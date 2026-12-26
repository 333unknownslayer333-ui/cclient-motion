#![no_std]
#[panic_handler]
fn panic(_: &core::panic::PanicInfo) -> ! { loop { core::hint::spin_loop() } }

type Handle = *mut core::ffi::c_void;

// JNI direct ByteBuffer. The second half is workspace; no allocator or retained pointers.
#[no_mangle]
pub unsafe extern "system" fn Java_lagoon_RustCore_sortRows(env:Handle,_:Handle,buf:Handle,count:i32)->u8 {
    if buf.is_null() || !(2..=65536).contains(&count) {return 0}
    let api=*(env as *const *const Handle);
    let address:unsafe extern "system" fn(Handle,Handle)->Handle=core::mem::transmute(*api.add(230));
    let capacity:unsafe extern "system" fn(Handle,Handle)->i64=core::mem::transmute(*api.add(231));
    if capacity(env,buf)<count as i64*16 {return 0}
    let base=address(env,buf) as *mut u64;
    if base.is_null(){return 0}
    let n=count as usize;
    // A changed timestamp usually displaces just one dialog. Verify both
    // sorted runs before modifying the input, then move only the affected range.
    let key=|i:usize| base.add(i).read_unaligned();
    let mut pivot=1;
    while pivot<n && key(pivot-1)>=key(pivot) {pivot+=1;}
    if pivot==n {return 1}
    let mut tail=pivot+1;
    while tail<n && key(tail-1)>=key(tail) {tail+=1;}
    if tail==n {
        if pivot+1==n || key(pivot-1)>=key(pivot+1) {
            let item=key(pivot);
            let mut j=pivot;
            while j>0 && key(j-1)<item {
                base.add(j).write_unaligned(key(j-1));
                j-=1;
            }
            base.add(j).write_unaligned(item);
            return 1
        }
        if pivot==1 || key(pivot-2)>=key(pivot) {
            let item=key(pivot-1);
            let mut j=pivot-1;
            while j+1<n && key(j+1)>item {
                base.add(j).write_unaligned(key(j+1));
                j+=1;
            }
            base.add(j).write_unaligned(item);
            return 1
        }
    }
    let mut width=1;
    let mut src=base;
    let mut dst=base.add(n);
    while width<n {
        let mut start=0;
        while start<n {
            let mid=(start+width).min(n);
            let end=(mid+width).min(n);
            let (mut i,mut j)=(start,mid);
            for out in start..end {
                let take_left=j==end || (i<mid && src.add(i).read_unaligned()>=src.add(j).read_unaligned());
                let at=if take_left {i+=1;i-1} else {j+=1;j-1};
                dst.add(out).write_unaligned(src.add(at).read_unaligned());
            }
            start=end;
        }
        core::mem::swap(&mut src,&mut dst);
        width*=2;
    }
    if src==base {1} else {2}
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_device(_:Handle,_:Handle,low:u8,ram:i64,heap:i64,cores:i32)->i32{
    if low!=0 || (0<ram && ram<=3072) || heap<=128 || cores<=2 {0}
    else if ram>=5600 && heap>=256 && cores>=6 {2} else {1}
}

// Java Math.round for positive floats. Round the fractional part separately.
fn size(x:f32)->i32 {
    let n=x as i32;
    (n.saturating_add((x-n as f32>=0.5) as i32)).max(1)
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_dimensions(_:Handle,_:Handle,w:i32,h:i32,tier:i32,kind:i32)->i64 {
    let edge=w.max(h);
    let (a,b)=if kind==2 {
        let d=if w>18 { size(w as f32 * if tier==0 {0.75} else {0.82}).max(18) } else {w};
        (d,d)
    } else if w<=0 || h<=0 || edge<=144 {(w,h)} else {
        let factor=match (kind,tier) {(1,0)=>0.60,(1,2)=>0.75,(1,_)=>0.71,(_,0)=>0.68,_=>0.78};
        let lower=144.0/edge as f32;
        let scale=if lower>factor {lower} else {factor};
        (size(w as f32*scale),size(h as f32*scale))
    };
    ((a as i64)<<32) | (b as u32 as i64)
}

// Called once per completed window. Low byte = level, next bytes = slow/fast streak.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_window(_:Handle,_:Handle,mut level:i32,bad:i32,good:i32,count:i32,span:i64)->i32 {
    let rate=count as i64*1000;
    let slow=if rate<56*span { (bad+1).min(2) } else {0};
    let fast=if rate>=58*span { (good+1).min(8) } else {0};
    if slow>=2 && level<2 {level+=1}
    else if fast>=8 && level>0 {level-=1}
    else {return level | slow<<8 | fast<<16}
    level
}

// Positive durations in ms. Keep very short effects and disabled animation unchanged.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_duration(_:Handle,_:Handle,ms:i32)->i32 {
    if ms<=80 {ms} else {(ms-ms/5).max(80)}
}

// One step per active list, never per row. Approximate exp(-x) by halving
// the argument and squaring a [2/2] Pade approximation four times.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_wave(_:Handle,_:Handle,wave:f32,speed:f32,dt:i32)->f32 {
    let x=speed.abs()-0.105;
    let target=if x<=0.0 {0.0} else {
        let v=x/(x+0.675)*1.24;
        (if v>1.0 {1.0} else {v}).copysign(speed)
    };
    if target==0.0 && wave==0.0 {return 0.0}
    let tau=if target*wave<0.0 {19.0} else if target.abs()>wave.abs() {26.0} else {42.0};
    let u=dt.clamp(0,140) as f32/(16.0*tau);
    let p=12.0+u*u;
    let mut decay=(p-6.0*u)/(p+6.0*u);
    for _ in 0..4 {decay*=decay;}
    let next=target+(wave-target)*decay;
    if next.abs()<0.012 {0.0} else {next}
}

#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_lens(_:Handle,_:Handle,t:f32)->f32 {
    1.0-(1.0-t)*(1.0-t)*(1.0+0.45*t)
}

// Match the existing fit-by-long-side rule for normal channel JPEGs.
// Return zero when the old sampled bitmap already fits or the aspect ratios
// differ (a crop, album tile, rotated source, etc.). No source pixels cross JNI.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_jpegTarget(
    _:Handle, _:Handle, w:i32, h:i32, sample:i32, fw:f32, fh:f32
)->i64 {
    if !(1..=16384).contains(&w) || !(1..=16384).contains(&h)
        || w as i64*h as i64>32_000_000 || !(1..=128).contains(&sample)
        || !(128.0..=4096.0).contains(&fw) || !(128.0..=4096.0).contains(&fh) {
        return 0;
    }
    let sw=w as f32/sample as f32;
    let sh=h as f32/sample as f32;
    if sw<=fw+20.0 || sh<=fh || (sw*fh-sh*fw).abs()>0.025*sw*fh {return 0}
    let ratio=if w>h && fw>fh {sw/fw} else {sh/fh};
    let x=(sw/ratio) as i32;
    let y=(sh/ratio) as i32;
    if x<1 || y<1 || ratio<1.10 || sw*sh-((x*y) as f32)<32768.0 {return 0}
    ((x as i64)<<32)|y as i64
}

// Transition curves are sampled once at the Android clock's millisecond resolution.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_curve(_:Handle,_:Handle,mode:i32,t:f32)->f32 {
    if t<=0.0 {return 0.0}
    if t>=1.0 {return 1.0}
    if mode==1 {
        let u=t-1.0;
        return u*u*(2.02*u+1.02)+1.0;
    }
    let mut u=1.0-t;
    if mode==2 {
        // CubicBezier(.23,1,.32,1). Invert the x coordinate, then evaluate y.
        let (mut lo,mut hi)=(0.0,1.0);
        for _ in 0..20 {
            let a=(lo+hi)*0.5;
            let x=a*(0.69+a*(-0.42+0.73*a));
            if x<t {lo=a} else {hi=a}
        }
        u=1.0-(lo+hi)*0.5;
    }
    1.0-u*u*u
}

// Same gesture thresholds as the Android navigator. Positive velocity closes.
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_cancelSwipe(_:Handle,_:Handle,x:f32,vx:f32,vy:f32,threshold:f32,modern:u8)->u8 {
    ((x<threshold || (modern!=0 && vx< -1000.0)) && (vx<3500.0 || vx.abs()<vy.abs())) as u8
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_settle(_:Handle,_:Handle,distance:f32,width:i32,cancel:u8,modern:u8)->i32 {
    let (base,min)=match (cancel!=0,modern!=0) {
        (true,true)=>(320.0,320),(true,false)=>(320.0,120),
        (false,true)=>(200.0,380),_=>(200.0,50)
    };
    let ms=((base/width.max(1) as f32*distance) as i32).clamp(min,380);
    ms-ms/5
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_fling(_:Handle,_:Handle,velocity:i32,unit:f32)->i32 {
    let v=(velocity as f32).abs();
    if unit<=0.0 || v<=unit {return velocity}
    // Soft knee above 2400 dp/s. Never accelerate slow flings or reverse direction.
    let excess=v-unit;
    let adjusted=unit+excess*(1.0-0.18*excess/v);
    adjusted.copysign(velocity as f32) as i32
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_blocks(_:Handle,_:Handle,lines:i32,per:i32)->i32 {
    if lines<=0 || per<=0 {return 0}
    // The app supplies only 5 and 10; use constant division on ARMv7.
    if per==5 {1+(lines-1)/5} else {1+(lines-1)/10}
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_cache(_:Handle,_:Handle,mb:i32,low:u8)->i32 {
    let total=(mb.max(7) as f32 / 7.0) as i32;
    let cap=if mb<192 {15} else if low!=0 {24} else {30};
    total.min(cap)*1048576
}
#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_trim(_:Handle,_:Handle,limit:i32,used:i32)->i32 {
    // At most 512 KiB of headroom after an overflow. Avoid eviction bursts.
    if limit<1048576 || used<=limit {return limit}
    limit-(limit>>6).min(524288)
}

// Direct buffer: each row's (top,height) becomes (offset,shrink).
// One JNI transition per list frame. A stale/invalid buffer falls back to Java.
#[no_mangle]
pub unsafe extern "system" fn Java_lagoon_RustCore_scrollRows(
    env:Handle,_:Handle,buf:Handle,count:i32,wave:f32,speed:f32,dt:i32,
    top:f32,inv_range:f32,scale:u8
)->f32 {
    if buf.is_null() || !(1..=128).contains(&count) {return 2.0}
    let api=*(env as *const *const Handle);
    let address:unsafe extern "system" fn(Handle,Handle)->Handle=core::mem::transmute(*api.add(230));
    let capacity:unsafe extern "system" fn(Handle,Handle)->i64=core::mem::transmute(*api.add(231));
    if capacity(env,buf)<count as i64*8 {return 2.0}
    let base=address(env,buf) as *mut f32;
    if base.is_null(){return 2.0}
    let wave=Java_lagoon_RustCore_wave(env,buf,wave,speed,dt);
    if wave==0.0 {return 0.0}
    for i in 0..count as usize {
        let p=base.add(2*i);
        let h=p.add(1).read_unaligned();
        let pos=((p.read_unaligned()+0.5*h-top)*inv_range).clamp(0.0,1.0);
        let incoming=if wave>0.0 {pos} else {1.0-pos};
        let weight=incoming*incoming*(3.0-2.0*incoming);
        let amount=wave*(0.04+0.96*weight);
        let dy=amount*h*0.425;
        let shrink=amount.abs()*incoming;
        p.write_unaligned(if dy.abs()<1.0 {0.0} else {dy});
        p.add(1).write_unaligned(if scale!=0 && shrink>0.095 {shrink} else {0.0});
    }
    wave
}

unsafe fn floats(env:Handle,buf:Handle,n:usize)->*mut f32 {
    if buf.is_null(){return core::ptr::null_mut()}
    let api=*(env as *const *const Handle);
    let addr:unsafe extern "system" fn(Handle,Handle)->Handle=core::mem::transmute(*api.add(230));
    let cap:unsafe extern "system" fn(Handle,Handle)->i64=core::mem::transmute(*api.add(231));
    if cap(env,buf)<(4*n) as i64{return core::ptr::null_mut()}
    addr(env,buf) as *mut f32
}
#[no_mangle]
pub unsafe extern "system" fn Java_lagoon_RustCore_timeline(env:Handle,_:Handle,buf:Handle,mode:i32,ms:i32)->u8 {
    if !(1..=4096).contains(&ms){return 0}
    let ptr=floats(env,buf,ms as usize+1);
    if ptr.is_null(){return 0}
    for i in 0..=ms {
        ptr.add(i as usize).write_unaligned(Java_lagoon_RustCore_curve(env,buf,mode,i as f32/ms as f32));
    }
    1
}
#[no_mangle]
pub unsafe extern "system" fn Java_lagoon_RustCore_springs(env:Handle,_:Handle,buf:Handle,lift:f32,drag:f32,dt:f32)->i32 {
    let ptr=floats(env,buf,4);
    if ptr.is_null() || !(0.0..=0.05).contains(&dt){return -1}
    let mut steps=1;
    while (steps as f32)<dt*240. {steps+=1;}
    let h=dt/steps as f32;
    let mut active=0;
    for i in 0..2 {
        let p=ptr.add(i*2);
        let(mut v,mut speed)=(p.read_unaligned(),p.add(1).read_unaligned());
        let target=if i==0{lift}else{drag};
        for _ in 0..steps{
            speed+=((target-v)*920.-41.*speed)*h;
            v+=speed*h;
        }
        if (v-target).abs()>0.001 || speed.abs()>0.025 {active=1}
        else {v=target;speed=0.;}
        p.write_unaligned(v);p.add(1).write_unaligned(speed);
    }
    active
}

#[no_mangle]
pub extern "system" fn Java_lagoon_RustCore_decodeSample(_:Handle,_:Handle,w:f32,h:f32,x:f32,y:f32,mode:i32)->i32{
    if !(w>0. && h>0. && x>0. && y>0.) {return 1}
    let mut scale=match mode{
        0 if x>=y && w>h => (w/x).max(h/y),
        1 => (w.min(h)/x)*6.,
        2 => (w/x).max(h/y),
        _ => (w/x).min(h/y)
    };
    scale=scale.min(16777216.);
    if mode>=2 {
        let n=(scale as i32).max(1);
        return if n%2==0 {n} else {1<<(31-n.leading_zeros())}
    }
    if scale<1.2 && mode==0 || scale<=1. {return 1}
    let mut n=2;
    while if mode==1 {(n*2) as f32<=scale} else {((n*2) as f32)<scale} {n*=2;}
    n
}
