package lagoon;
class TestMotion {
    public static void main(String[] args) {
        if(MotionTiming.PAGE!=120 || MotionTiming.PREVIEW!=152 || MotionTiming.TABS!=304 ||
           MotionTiming.PRESS!=84 || MotionTiming.RELEASE!=184 || MotionTiming.shorten(0)!=0 ||
           MotionTiming.shorten(245)!=196 || MotionTiming.shorten(210)!=168)throw new AssertionError();
        for(int mode=0;mode<3;mode++){
            MotionTiming.Transition tr=MotionTiming.transition(mode!=0,mode==1);
            if(tr.at(0)!=0 || tr.at(tr.duration)!=1)throw new AssertionError();
            for(int i=1;i<tr.duration;i++){
                double t=(double)i/tr.duration,u=t-1;
                double ref=mode==1?1+u*u*(2.02*u+1.02):1+u*u*u;
                if(mode==2){
                    double a=0,b=1;
                    for(int j=0;j<40;j++){
                        double m=(a+b)/2,n=1-m;
                        if(3*n*n*m*.23+3*n*m*m*.32+m*m*m<t)a=m;else b=m;
                    }
                    ref=1-Math.pow(1-b,3);
                }
                if(Math.abs(tr.at(i)-ref)>.00001)throw new AssertionError(mode+" "+i);
            }
        }
        System.out.println("Transition curves OK");
        float last=0;
        for(int i=0;i<=1000;i++){
            float v=RustCore.lens(i/1000f);
            if(!(v>=last && v<=1)) throw new AssertionError();
            last=v;
        }
        double max=0;
        for(int i=-20;i<=20;i++) for(int j=-50;j<=50;j++) for(int dt=1;dt<=140;dt++){
            float w=i*.05f,s=j*.08f;
            float x=Math.max(0,Math.abs(s)-.105f);
            float target=Math.copySign(Math.min(1f,x/(x+.675f)*1.24f),s);
            double tau=target*w<0?19:Math.abs(target)>Math.abs(w)?26:42;
            float ref=target+(w-target)*(float)Math.exp(-dt/tau);
            float v=ChatFlow.advance(w,s,dt);
            if(!(Math.abs(v)<=1))throw new AssertionError();
            if(Math.abs(ref)<.01201 && v==0)continue;
            max=Math.max(max,Math.abs(ref-v));
        }
        if(max>.00001)throw new AssertionError(max);
        System.out.println("Motion OK: 579740 steps, maximum error "+max);
    }
}
