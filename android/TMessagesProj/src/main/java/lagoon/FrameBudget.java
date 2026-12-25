package lagoon;

/** Counts active UI updates only. No timer or render loop. */
final class FrameBudget {
    private long previous=-1, span;
    private int count,bad,good;
    int level;
    void resetWindow(){previous=-1; span=0; count=bad=good=0;}
    boolean frame(long now){
        long gap=now-previous;
        if(previous<0 || gap>120 || gap<0) {
            resetWindow();
            previous=now;
            return false;
        }
        if(gap==0)return false;
        previous=now;
        span+=gap;
        count++;
        if(span<500)return false;
        if(RustCore.ready){
            int state=RustCore.window(level,bad,good,count,span);
            int old=level;
            level=state&255;
            bad=(state>>>8)&255;
            good=state>>>16;
            count=0; span=0;
            return old!=level;
        }
        bad=count*1000L<56*span?bad+1:0;
        good=count*1000L>=58*span?good+1:0;
        count=0;span=0;
        if(bad>=2 && level<2){level++;bad=good=0;return true;}
        if(good>=8 && level>0){level--;bad=good=0;return true;}
        return false;
    }
    int effective(int thermal,boolean saving){
        if(thermal>=3 || saving)return 2;
        return Math.max(level,thermal>=2?1:0);
    }
}
