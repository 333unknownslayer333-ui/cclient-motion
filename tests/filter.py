from pathlib import Path
import tempfile,subprocess
s=Path("TMessagesProj/src/main/java/lagoon/Clo.java").read_text(encoding="utf-8")
code=s[s.index("    private static final java.util.regex.Pattern EMPTY_REPLY"):s.index("    static final String MODEL")]
assert 'result==null || result.length()==0' not in s and 'if(!used.contains(i))' not in s
assert 'if(!useful(body))continue;' in s and '||!useful(raw.message))continue;' in s
assert s.count("if(!useful(body))continue;")==2
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Trial.java'
 p.write_text('import java.util.*; class Trial {\n'+code+'''
 public static void main(String[] args) {
 String[] keep={"Ок.","Ага","Угу","Спс","Буду в 7","Опоздаю","Я у входа","Где ты?","Давай завтра","Купи молоко","Код домофона 135","18:30","Посмотри https://example.com","Привет, как дела?","Встречу отменили","Да, заберу","Не могу","Я дома"};
 String[] skip={"👍","ахахах","...","https://example.com","привет!","Купи сейчас!","Забери бонус по ссылке","#реклама Новая коллекция","Скидка 20% до пятницы","Подпишись на канал","Акция до завтра https://example.com","[Фото]","[Вложение]","😂😂"};
 for(String t:keep)assert useful(t):t;
 for(String t:skip)assert !useful(t):t;
 System.out.println("OK: "+keep.length+" kept, "+skip.length+" filtered");
 }}''',encoding='utf-8')
 subprocess.run(['java','-Dfile.encoding=UTF-8','-ea',str(p)],check=True)
