from pathlib import Path
import sqlite3,re
s=Path("TMessagesProj/src/main/java/lagoon/Clo.java").read_text(encoding="utf-8")
assert s.count('new Scan(')==1 and s.index('report.setOnClickListener')<s.index('new Scan(')<s.index('final Runnable tick')
assert s.index('if(sources.isEmpty() || key.isEmpty())') < s.index('generate(key,MODEL,(fallback?brief:"")+input,false,false)')
db=sqlite3.connect(':memory:')
db.executescript('''
CREATE TABLE dialogs(did INTEGER PRIMARY KEY, unread_count INTEGER, date INTEGER, unread_count_i INTEGER);
CREATE TABLE messages_v2(uid INTEGER,mid INTEGER,out INTEGER,read_state INTEGER,date INTEGER,data BLOB,replydata BLOB);
INSERT INTO dialogs VALUES(12,0,120,0),(13,1,55,0),(14,0,10,0),(-15,8,112,1),(16,1,118,0);
INSERT INTO messages_v2 VALUES(12,7,0,1,115,'read',null),(12,8,1,0,120,'outgoing',null),(12,9,0,3,80,'old read',null),(13,5,0,2,55,'old unread',null),(-15,8,0,0,110,'mention',null),(-15,9,0,0,112,'newer',null),(16,1,0,0,117,'new',null),(16,2,1,0,118,'answer',null);
''')
dialogs=re.search(r'"(SELECT did FROM dialogs WHERE did>0.*)"\);',s)[1].replace('"+since+"','100')
groups=re.search(r'"(SELECT did FROM dialogs WHERE did<0.*)"\);',s)[1]
assert list(db.execute(dialogs))==[(12,),(16,),(13,)]
assert list(db.execute(groups))==[(-15,)]
def rows(did):
 a=re.search(r'"(SELECT mid,date,data,read_state,replydata .*?)"\+did',s)[1]
 b=re.search(r'"( AND out=0 AND mid>0 AND )"\+where\+"( ORDER BY mid DESC LIMIT )"',s)
 where=re.search(r'String where=did>0\?"(.*)":"(.*)";',s)[1 if did>0 else 2].replace('"+since+"','100')
 return [row[0] for row in db.execute(a+str(did)+b[1]+where+b[2]+str(12 if did>0 else 40))]
assert rows(12)==[7] and rows(13)==[5] and rows(-15)==[9,8] and rows(16)==[1]
print('OK: manual scan, Gemini fallback, cutoff, old unread, groups, outgoing excluded')