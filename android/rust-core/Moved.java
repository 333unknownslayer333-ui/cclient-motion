package lagoon;
import java.util.*;
import java.nio.*;
class Moved {
 public static void main(String[] args){
  Random rand=new Random(124);
  for(int n:new int[]{2,3,7,96,999,65536}){
   ByteBuffer b=ByteBuffer.allocateDirect(n*16).order(ByteOrder.nativeOrder());
   long[] a=new long[n];
   for(int test=0;test<100;test++){
    for(int i=0;i<n;i++)a[i]=test%5==0?rand.nextInt(300):n-i;
    a[rand.nextInt(n)]=rand.nextInt(n*2);
    for(int i=0;i<n;i++)b.putLong(i*8,a[i]);
    int k=RustCore.sortRows(b,n);assert k==1||k==2;
    if(test%5!=0)assert k==1;
    Arrays.sort(a);
    for(int i=0;i<n;i++)assert b.getLong(((k-1)*n+i)*8)==a[n-i-1];
   }
  }
  System.out.println("600 reorder cases OK");
 }
}
