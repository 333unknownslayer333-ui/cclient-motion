from pathlib import Path
import tempfile,subprocess
s=Path("TMessagesProj/src/main/java/lagoon/Clo.java").read_text(encoding="utf-8")
code=s[s.index("    static List<List<Entry>> groupForReport"):s.index("    static boolean copied")]
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Trial.java'
 p.write_text('import java.util.*; class Trial {record Entry(long dialog,long sender,int id){} '+code+'''
 public static void main(String[] args) {
 List<List<Entry>> groups=groupForReport(List.of(new Entry(5,5,10),new Entry(-1,5,9),new Entry(5,5,8),new Entry(-1,6,7),new Entry(5,5,6),new Entry(-2,0,4),new Entry(-2,0,3)));
 assert groups.size()==5;
 assert groups.get(0).stream().map(Entry::id).toList().equals(List.of(6,8,10));
 assert groups.get(1).get(0).id==9 && groups.get(2).get(0).id==7;
 System.out.println("OK grouping, order, separate chats, separate authors, anonymous messages");
 }}''',encoding='utf-8')
 subprocess.run(['java','-Dfile.encoding=UTF-8','-ea',str(p)],check=True)