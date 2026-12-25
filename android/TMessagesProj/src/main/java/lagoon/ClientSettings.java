package lagoon;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;
import java.util.ArrayList;
import org.telegram.ui.Components.*;
import org.telegram.ui.ThemeActivity;
import static org.telegram.ui.Components.UItem.*;

public final class ClientSettings extends UniversalFragment {
    private static final String[] TONES={"Прилив","Сирень","Хвоя","Терракота","Графит"};
    private final boolean palette;
    public ClientSettings(){this(false);}
    private ClientSettings(boolean palette){this.palette=palette;}
    public CharSequence getTitle(){return palette?"Цвет акцента":"Настройки cclient";}
    private void refresh(){
        if(listView!=null && listView.adapter!=null)listView.adapter.update(true);
    }
    public void onResume(){super.onResume();refresh();}
    public void fillItems(ArrayList<UItem> rows,UniversalAdapter adapter){
        Activity a=getParentActivity();
        if(a==null)return;
        SharedPreferences p=Zoom.prefs(a);
        int tone=Style.tone(p);
        if(palette){
            for(int i=0;i<TONES.length;i++)rows.add(asRadio(100+i,TONES[i]).setChecked(i==tone));
            rows.add(asShadow(null));
            return;
        }
        boolean lite=Zoom.userLight;
        rows.add(asHeader("Производительность"));
        rows.add(asCheck(1,"Упрощённый режим").setChecked(lite));
        rows.add(asCheck(2,"Жидкое стекло").setChecked(!lite&&!Zoom.userSimple).setEnabled(!lite));
        if(Build.VERSION.SDK_INT>=31)
            rows.add(asCheck(3,"Размытие движения").setChecked(!lite&&Motion.blur).setEnabled(!lite));
        rows.add(asShadow("Упрощённый режим убирает стекло, размытие движения и часть анимаций. После выключения прежние настройки восстановятся."));
        rows.add(asHeader("Оформление"));
        rows.add(asCheck(17,"Обводка стекла").setChecked(Zoom.glassRim));
        rows.add(asCheck(16,"Переливающаяся обводка сообщений").setChecked(Zoom.glassRim && Zoom.bubbleRim).setEnabled(Zoom.glassRim));
        rows.add(asShadow("Выключите обводку стекла, чтобы убрать контуры кнопок, панелей и сообщений. Размытие и прозрачность сохранятся."));
        rows.add(asCheck(15,"Локальный Telegram Premium").setChecked(Zoom.localPremium));
        rows.add(asShadow("В «Оформлении профиля» можно менять цвет фона, имени и цитат. Также доступны звезда у имени, метки папок, видеоаватары при автовоспроизведении, градиенты аватара, значки приложения и компактная панель эмодзи. Подписка и серверные лимиты не меняются."));
        rows.add(asButton(4,"Оформление профиля"));
        rows.add(asButton(5,"Цвет акцента",TONES[tone]));
        rows.add(asButton(6,"Масштаб интерфейса",p.getInt("zoom", Zoom.DEFAULT_PERCENT)+"%"));
        rows.add(asButton(7,"Темы и цвета"));
        rows.add(asButton(8,"Загрузить тему из файла"));
        rows.add(asShadow(null));
        rows.add(asHeader("Clo"));
        rows.add(asCheck(9,"Показывать Clo в чатах").setChecked(p.getBoolean("show_clo",true)));
        rows.add(asButton(10,"Написать Clo"));
        rows.add(asButton(11,"Настройки Clo"));
        rows.add(asShadow(null));
        rows.add(asHeader("Ввод текста"));
        rows.add(asCheck(12,"Скрывать подсказки Gboard").setChecked(Zoom.compactKeyboard));
        rows.add(asShadow(null));
        rows.add(asHeader("Конфиденциальность"));
        rows.add(asButton(13,"Удалённые сообщения"));
        rows.add(asCheck(14,"Режим призрака").setChecked(Zoom.ghost));
        rows.add(asShadow("Для всех аккаунтов на этом устройстве. Ответы, реакции и другие сеансы могут выдать вашу активность."));
    }
    public boolean onLongClick(UItem i,View v,int pos,float x,float y){return false;}
    public void onClick(UItem i,View v,int pos,float x,float y){
        Activity a=getParentActivity();
        if(a==null)return;
        SharedPreferences p=Zoom.prefs(a);
        if(palette){
            if(i.id>=100&&i.id<100+TONES.length){
                p.edit().putInt("client_tone",i.id-100).apply();
                finishFragment();
            }
            return;
        }
        switch(i.id){
            case 1:
                Zoom.userLight=!Zoom.userLight;
                p.edit().putBoolean("light_mode",Zoom.userLight).apply();
                break;
            case 2:
                if(Zoom.userLight)return;
                Zoom.userSimple=!Zoom.userSimple;
                p.edit().putBoolean("glass_effect_2",!Zoom.userSimple).apply();
                break;
            case 3:
                if(Zoom.userLight||Build.VERSION.SDK_INT<31)return;
                Motion.blur=!Motion.blur;
                p.edit().putBoolean("blur",Motion.blur).apply();
                break;
            case 4:new Style(a).profile();return;
            case 5:presentFragment(new ClientSettings(true));return;
            case 6:new Style(a).scale();return;
            case 7:presentFragment(new ThemeActivity(0));return;
            case 8:Style.importTheme(a);return;
            case 9:
                p.edit().putBoolean("show_clo",!p.getBoolean("show_clo",true)).apply();
                View clo=a.getWindow().getDecorView().findViewWithTag("lagoon_clo");
                if(clo instanceof Clo)((Clo)clo).refreshVisibility();
                break;
            case 10:Clo.ask(a);return;
            case 11:Clo.settings(a);return;
            case 12:
                Zoom.compactKeyboard=!Zoom.compactKeyboard;
                p.edit().putBoolean("compact_keyboard",Zoom.compactKeyboard).apply();
                break;
            case 13:History.open(a);return;
            case 14:
                Zoom.setGhost(!Zoom.ghost);
                p.edit().putBoolean("ghost",Zoom.ghost).apply();
                break;
            case 17:
                Zoom.glassRim=!Zoom.glassRim;
                p.edit().putBoolean("glass_rim",Zoom.glassRim).apply();
                break;
            case 16:
                if(!Zoom.glassRim)return;
                Zoom.bubbleRim=!Zoom.bubbleRim;
                p.edit().putBoolean("bubble_rim",Zoom.bubbleRim).apply();
                break;
            case 15:
                Zoom.localPremium=!Zoom.localPremium;
                p.edit().putBoolean("local_premium",Zoom.localPremium).apply();
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogFiltersUpdated);
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.mainUserInfoChanged);
                break;
            default:return;
        }
        if(i.id<=3){
            Zoom.refreshQuality(Zoom.pressure);
            Quality q=Quality.current.get();
            if(q!=null)q.schedule();
            a.getWindow().getDecorView().invalidate();
        }
        if(i.id==16 || i.id==17) {
            GlassButton.themeRevision++;
            a.getWindow().getDecorView().invalidate();
            getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.updateInterfaces, org.telegram.messenger.MessagesController.UPDATE_MASK_ALL);
        }
        refresh();
    }
}
