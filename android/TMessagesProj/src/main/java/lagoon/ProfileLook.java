package lagoon;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.WeakHashMap;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;

public final class ProfileLook {
    static final String[] NAMES={"Аврора","Орбита","Золото","Неон","Пульс","Лёд","Искры","Плёнка"};
    static final int[][] PAIRS={
        {0xff8251ec,0xff20d9dd},{0xffff90cc,0xff805eff},{0xffffb536,0xffffefb8},{0xffe737c3,0xff516bff},
        {0xffff5766,0xffffbe60},{0xff7c91ff,0xffb7fbff},{0xffbb81ff,0xffffbfef},{0xff727788,0xffedf2fa}};
    static final int[][] COLORS={
        {0xff5530a0,0xffa05fd2},{0xff19437b,0xff168fc6},{0xff07605a,0xff1a9981},{0xff8c2849,0xffc05467},
        {0xff292f46,0xff667397},{0xff7b4514,0xffc67c31},{0xff324192,0xffab5292},{0xff0c5364,0xff5564bc}};
    private static final WeakHashMap<View,Ring> attached=new WeakHashMap<>();
    static int index(SharedPreferences p,String key,int max){
        int i=p.getInt(key,-1);
        return i>=0&&i<max?i:-1;
    }
    public static int displayColor(org.telegram.tgnet.TLRPC.User user){
        if(user!=null && user.self && Zoom.localPremium){
            int local=nameColor(user.id);
            if(local>=0)return local;
        }
        return org.telegram.messenger.UserObject.getColorId(user);
    }
    private static int nameColor(long uid){
        if(!Zoom.localPremium||uid<=0)return -1;
        android.content.Context ctx=org.telegram.messenger.ApplicationLoader.applicationContext;
        return ctx==null?-1:index(Zoom.prefs(ctx),"name_tint_"+uid,7);
    }
    private static final MessagesController.PeerColor[] palette=new MessagesController.PeerColor[8];
    public static MessagesController.PeerColor color(android.content.Context ctx,long uid){
        if(!Zoom.localPremium||ctx==null||uid<=0)return null;
        int i=index(Zoom.prefs(ctx),"header_tint_"+uid,COLORS.length);
        if(i<0)return null;
        if(palette[i]==null)palette[i]=MessagesController.PeerColor.localHeader(COLORS[i][0],COLORS[i][1]);
        return palette[i];
    }
    public static void attach(View avatar,long uid){
        if(avatar==null)return;
        Ring ring=attached.get(avatar);
        if(ring==null){
            ring=new Ring();
            attached.put(avatar,ring);
            avatar.getOverlay().add(ring);
            final Ring target=ring;
            avatar.addOnLayoutChangeListener((v,a,b,c,d,e,f,g,h)->target.setBounds(0,0,c-a,d-b));
        }
        ring.uid=uid;
        ring.setBounds(0,0,avatar.getWidth(),avatar.getHeight());
        ring.refresh(Zoom.prefs(avatar.getContext()));
    }
    static final class Ring extends Drawable {
        long uid;
        int type=-1, legacy,alpha=255;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect=new RectF();
        final Path marks=new Path();
        Shader tint;
        void refresh(SharedPreferences prefs){
            String key="frame_"+uid;
            legacy=prefs.contains(key)?0:prefs.getInt("profile_accent",0);
            type=index(prefs,key,8);
            prepare();
        }
        @Override protected void onBoundsChange(Rect b){prepare();}
        void prepare(){
            if(type>=0){
                int[] pair=PAIRS[type];
                tint=new SweepGradient(getBounds().exactCenterX(),getBounds().exactCenterY(),
                    new int[]{pair[0],pair[1],0xfff9f4ff,pair[0],pair[1],pair[0]},null);
            }else tint=null;
            invalidateSelf();
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();
            if((type<0&&legacy==0)||b.isEmpty())return;
            float unit=Math.min(b.width(),b.height())/100f;
            c.save();c.translate(b.exactCenterX(),b.exactCenterY());c.scale(unit,unit);
            p.setShader(tint);p.setColor(type<0?legacy:Color.WHITE);p.setAlpha(alpha);
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(type==0?4.6f:2.8f);
            if(type==4 || type==7){
                int n=type==4?24:40;
                rect.set(-47,-47,47,47);
                p.setStrokeCap(Paint.Cap.BUTT);p.setStrokeWidth(4);
                for(int i=0;i<n;i++)c.drawArc(rect,i*360f/n,240f/n,false,p);
                p.setStrokeWidth(.9f);c.drawCircle(0,0,44,p);
            }else if(type==5){
                marks.rewind();
                for(int i=0;i<=24;i++){
                    double a=i*Math.PI/12;
                    float r=i%2==0?49:44;
                    float x=r*(float)Math.cos(a),y=r*(float)Math.sin(a);
                    if(i==0)marks.moveTo(x,y);else marks.lineTo(x,y);
                }
                marks.close();p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(marks,p);
            }else{
                if(type==3){p.setAlpha(alpha/4);p.setStrokeWidth(9);c.drawCircle(0,0,45,p);p.setAlpha(alpha);p.setStrokeWidth(2.4f);}
                c.drawCircle(0,0,type==1||type==6?45:47,p);
                if(type==2||type==3){p.setStrokeWidth(1.3f);c.drawCircle(0,0,43,p);}
                if(type==1){
                    c.rotate(-26);rect.set(-51,-17,51,17);p.setStrokeWidth(2);
                    c.drawArc(rect,130,92,false,p);c.drawArc(rect,-50,92,false,p);
                    p.setStyle(Paint.Style.FILL);c.drawCircle(44,8,4,p);
                }
                if(type==6||type==2){
                    p.setStyle(Paint.Style.FILL);
                    for(int i=0;i<4;i++){
                        c.rotate(i==0?38:90);
                        marks.rewind();marks.moveTo(0,-50);marks.lineTo(3,-46);marks.lineTo(8,-44);
                        marks.lineTo(3,-42);marks.lineTo(0,-36);marks.lineTo(-3,-42);
                        marks.lineTo(-8,-44);marks.lineTo(-3,-46);marks.close();
                        if(type==6)c.drawPath(marks,p);else c.drawCircle(0,-45,3.8f,p);
                    }
                }
            }
            c.restore();
        }
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    }
    public static void open(Activity activity,Runnable applied){
        if(activity!=null)new Style(activity).profile(applied);
    }
    static void controls(Style s,LinearLayout body,int account,Runnable applied){
        final long uid=UserConfig.getInstance(account).getClientUserId();
        if(uid<=0)return;
        SharedPreferences prefs=Zoom.prefs(s.a);
        body.addView(s.text("Рамка аватара",18,s.ink));
        String key="frame_"+uid;
        TextView[] buttons=new TextView[8];
        Runnable select=()->{
            int selected=index(prefs,key,8);
            for(int i=0;i<8;i++){
                buttons[i].setBackground(s.bg(i==selected?s.accent[0]:s.card,16));
                buttons[i].setTextColor(i==selected?Color.WHITE:s.ink);
                buttons[i].setSelected(i==selected);
            }
            for(Ring ring:attached.values())if(ring.uid==uid)ring.refresh(prefs);
        };
        for(int i=0;i<8;){
            LinearLayout row=new LinearLayout(s.a);
            body.addView(row);
            for(int k=0;k<4;k++){
                final int id=i++;
                TextView v=buttons[id]=s.text(NAMES[id],11,s.ink);
                v.setGravity(Gravity.CENTER);v.setPadding(0,s.dp(9),0,s.dp(8));
                Ring sample=new Ring();sample.type=id;sample.setBounds(0,0,s.dp(49),s.dp(49));
                v.setCompoundDrawables(null,sample,null,null);v.setCompoundDrawablePadding(s.dp(5));
                v.setOnClickListener(t->{prefs.edit().putInt(key,id).apply();select.run();});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(3,4,3,4);row.addView(v,lp);
            }
        }
        select.run();
        body.addView(s.action("Без рамки",v->{prefs.edit().putInt(key,-1).apply();select.run();}));
        if(Zoom.localPremium){
            swatches(s,body,prefs,"header_tint_"+uid,"Цвет профиля",8,applied);
            swatches(s,body,prefs,"name_tint_"+uid,"Цвет имени и цитат",7,applied);
        }else body.addView(s.text("Цвета профиля и имени доступны при включённом локальном Premium.",14,s.muted));
        body.addView(s.text("Оформление видно только тебе в cclient. Баннер может перекрывать фон профиля.",13,s.muted));
        TextView done=s.action("Готово",v->s.dialog.dismiss());
        done.setGravity(Gravity.CENTER);done.setTextColor(Color.WHITE);done.setBackground(s.gradient(28));PillPress.attach(done);body.addView(done);
    }
    private static void swatches(Style s,LinearLayout body,SharedPreferences prefs,String key,String title,int n,Runnable applied){
        body.addView(s.text(title,17,s.ink));
        TextView[] choices=new TextView[n];
        Runnable update=()->{
            int selected=index(prefs,key,n);
            for(int i=0;i<n;i++){
                choices[i].setText(i==selected?"✓":"");
                choices[i].setSelected(i==selected);
            }
        };
        for(int i=0;i<n;){
            LinearLayout row=new LinearLayout(s.a);body.addView(row);
            for(int k=0;k<4&&i<n;k++){
                final int id=i++;
                TextView v=choices[id]=s.text("",21,Color.WHITE);
                v.setContentDescription(title+" "+(id+1));v.setGravity(Gravity.CENTER);
                int[] colors=n==8?COLORS[id]:null;
                int tint=colors==null?Theme.getColor(Theme.keys_avatar_nameInMessage[id]):0;
                GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors==null?new int[]{tint,tint}:colors);
                g.setCornerRadius(s.dp(14));v.setBackground(g);
                v.setOnClickListener(t->{prefs.edit().putInt(key,id).apply();update.run();if(applied!=null)applied.run();});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,s.dp(48),1);lp.setMargins(4,4,4,4);row.addView(v,lp);
            }
        }
        body.addView(s.action("Вернуть цвет Telegram",v->{prefs.edit().remove(key).apply();update.run();if(applied!=null)applied.run();}));
        update.run();
    }
}
