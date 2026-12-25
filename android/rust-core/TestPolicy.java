package lagoon;
class TestPolicy {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  check(RustCore.ready);
  for(int x=0;x<=18000;x++){
   int v=RuntimePolicy.fling(x,2);
   check(v<=x && v>=0 && v==-RuntimePolicy.fling(-x,2));
   if(x<=4800)check(x==v);
   if(x>0)check(v>=RuntimePolicy.fling(x-1,2));
   for(int n:new int[]{5,10})check(RuntimePolicy.blocks(x,n)==(x+n-1)/n);
  }
  check(RuntimePolicy.cancelSwipe(33,50,100,50,false));
  check(!RuntimePolicy.cancelSwipe(33,3600,100,50,false));
  check(RuntimePolicy.cancelSwipe(333,-1200,100,50,true));
  check(RuntimePolicy.settle(400,1080,true,true)==256);
  check(RuntimePolicy.settle(400,1080,false,true)==304);
  for(int mb=16;mb<2048;mb++){
   int limit=RuntimePolicy.cache(mb,true);
   check(limit<=24*1048576 && limit>0);
   check(RuntimePolicy.trim(limit,limit)==limit);
   check(RuntimePolicy.trim(limit,limit+1)>=limit-524288);
  }
  System.out.println("Gesture, block count and cache checks OK");
 }
}
