package ae.ftlarabia.kinweek;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Offline outing planner with native community handoff. */
public final class PlannerActivity extends Activity {
    static final String ORIGIN="https://kinweek.thukalil.com/android/start/";
    static final int INK=0xff142e33, MUTED=0xff566e72, TEAL=0xff087a6c, MINT=0xffe8f7f1,
            CORAL=0xffe95538, WHITE=Color.WHITE, LINE=0xffdae5e3, FAINT=0xfff4f8f7;
    static final int FILL=ViewGroup.LayoutParams.MATCH_PARENT, WRAP=ViewGroup.LayoutParams.WRAP_CONTENT;
    static final ZoneId UAE=ZoneId.of("Asia/Dubai");
    static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEE, d MMM  ·  h:mm a",Locale.US);
    static final String[] TYPES={"All","Hangouts","Events","Holidays","Volunteering"};
    static class Idea {
        String key,title,place,about;
        int kind,pic,day,hour;
        Idea(String key,String title,String place,int kind,int pic,int day,int hour,String about){
            this.key=key;this.title=title;this.place=place;this.kind=kind;this.pic=pic;this.day=day;this.hour=hour;this.about=about;
        }
    }
    static final Idea[] IDEAS={
        new Idea("hike","Hatta family nature walk","Hatta, Dubai",1,R.drawable.hike,0,8,"Pick a public trail for a gentle walk with photo stops. Check access and distance with the group before you go."),
        new Idea("kite","Kite flying & beach picnic","Kite Beach, Dubai",1,R.drawable.kite,0,16,"Bring picnic blankets, snacks and a kite. Find a beach area where kite flying is allowed and settle in for sunset."),
        new Idea("cinema","Movie night under the stars","Zabeel Park, Dubai",2,R.drawable.cinema,0,19,"Find a family-friendly outdoor screening. Check the venue, age rating and ticket requirements before you invite families."),
        new Idea("cleanup","Beach clean-up crew","Al Khan Beach, Sharjah",4,R.drawable.cleanup,1,8,"Join a beach clean-up with an authorised organiser. Confirm age limits and equipment, then add the organiser to your volunteer plan for review. No fundraising."),
        new Idea("pottery","Clay play & pottery morning","Al Quoz, Dubai",2,R.drawable.pottery,1,10,"Find a pottery studio with a hands-on workshop. Check availability and suitable age groups before creating the outing."),
        new Idea("camp","Desert holiday campout","Mleiha, Sharjah",3,R.drawable.camp,7,15,"Plan a sunset picnic and stargazing with other families. Confirm an authorised campsite, access and reservation requirements first.")
    };
    SharedPreferences prefs;
    LinearLayout base,feed,filters;
    ScrollView scroll;
    int category=0, selection=-1, columns=1, inset, oldY=0;
    boolean savedOnly=false;
    Typeface normal,bold;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("personal_planner",MODE_PRIVATE);
        if(state!=null){category=state.getInt("category");savedOnly=state.getBoolean("saved");selection=state.getInt("selected",-1);oldY=state.getInt("y");}
        normal=getResources().getFont(R.font.dm);
        bold=Build.VERSION.SDK_INT>=28?Typeface.create(normal,740,false):Typeface.create(normal,Typeface.BOLD);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::previous);
        if(selection<0)home();else details(selection);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putBoolean("saved",savedOnly);state.putInt("category",category);
        state.putInt("selected",selection);state.putInt("y",selection<0?scroll.getScrollY():oldY);
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed(){previous();}
    void previous(){if(selection>=0)home();else finish();}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean row){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,WRAP,1f);}
    void add(LinearLayout container,View v,int top){LinearLayout.LayoutParams d=lp(FILL,WRAP);d.topMargin=dp(top);container.addView(v,d);}
    void gap(LinearLayout row,int n){row.addView(new View(this),lp(dp(n),1));}
    TextView text(String s,int size,int color,boolean heavy){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTypeface(heavy?bold:normal);t.setTextColor(color);
        if(heavy)t.setLetterSpacing(size>=22?-.04f:-.012f);
        t.setIncludeFontPadding(false);t.setLineSpacing(dp(2),1);
        return t;
    }
    ImageView img(int res){ImageView i=new ImageView(this);i.setImageResource(res);i.setScaleType(ImageView.ScaleType.FIT_CENTER);return i;}
    GradientDrawable round(int bg,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(bg);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    void action(View v,int bg,int radius,int stroke,Runnable r){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1f20645d),round(bg,radius,stroke),null));
        v.setOnClickListener(t->r.run());v.setFocusable(true);
    }
    TextView button(String title,int bg,int color,Runnable r){
        TextView v=text(title,15,color,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(46));v.setPadding(dp(17),dp(10),dp(17),dp(10));
        action(v,bg,28,bg==WHITE?LINE:0,r);return v;
    }
    void note(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void online(String path){
        Intent intent=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("route",path);startActivity(intent);finish();
    }
    void share(Idea a){
        Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT,a.title+" · A Kinweek idea for "+a.place+"\n"+ORIGIN+"?idea=idea-"+a.key);
        try{startActivity(Intent.createChooser(i,"Share outing idea"));}catch(ActivityNotFoundException e){note("No sharing app available.");}
    }
    void addEvent(Idea a){
        long t=slot(a).toInstant().toEpochMilli();
        Intent i=new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
        i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,t);
        i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME,t+3600000L);
        i.putExtra(CalendarContract.Events.TITLE,"Idea · "+a.title);
        i.putExtra(CalendarContract.Events.EVENT_LOCATION,a.place);
        i.putExtra(CalendarContract.Events.DESCRIPTION,"Personal outing idea. Confirm arrangements before going.\n"+ORIGIN+"?idea=idea-"+a.key);
        try{startActivity(i);}catch(ActivityNotFoundException e){note("A calendar app is required to add this idea.");}
    }
    boolean liked(Idea a){return prefs.getBoolean("liked_"+a.key,false);}
    void toggle(Idea a){prefs.edit().putBoolean("liked_"+a.key,!liked(a)).apply();}
    ZonedDateTime slot(Idea a){
        long v=prefs.getLong("time_"+a.key,0);
        ZonedDateTime now=ZonedDateTime.now(UAE);
        if(v>System.currentTimeMillis())return Instant.ofEpochMilli(v).atZone(UAE);
        LocalDate day=now.toLocalDate();
        day=day.getDayOfWeek()==DayOfWeek.SUNDAY?day.minusDays(1):day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
        ZonedDateTime t=day.plusDays(a.day).atTime(a.hour,0).atZone(UAE);
        return t.isAfter(now.plusHours(1))?t:t.plusWeeks(1);
    }
    void changeTime(int pos){
        Idea a=IDEAS[pos];ZonedDateTime initial=slot(a);
        DatePickerDialog dialog=new DatePickerDialog(this,(picker,y,m,d)->{
            TimePickerDialog clock=new TimePickerDialog(this,(v,h,min)->{
                ZonedDateTime date=LocalDate.of(y,m+1,d).atTime(h,min).atZone(UAE);
                if(!date.isAfter(ZonedDateTime.now(UAE))){note("Select a future date and time in the UAE.");return;}
                prefs.edit().putLong("time_"+a.key,date.toInstant().toEpochMilli()).putBoolean("liked_"+a.key,true).apply();
                details(pos);note("Personal date saved on this device.");
            },initial.getHour(),initial.getMinute(),false);
            clock.setTitle("UAE time");clock.show();
        },initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        dialog.show();
    }
    void shell(){
        int width=getResources().getConfiguration().screenWidthDp;
        columns=width<610?1:(width<970?2:3);
        inset=dp(Math.max(width<610?17:27,(width-1120)/2));
        scroll=new ScrollView(this);scroll.setBackgroundColor(WHITE);scroll.setFillViewport(true);
        if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener((view,ins)->{
            android.graphics.Insets d=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            view.setPadding(d.left,d.top,d.right,d.bottom);return ins;
        });
        base=box(false);base.setPadding(inset,dp(11),inset,dp(36));
        scroll.addView(base,new ScrollView.LayoutParams(FILL,WRAP));setContentView(scroll);
    }
    void header(boolean back){
        LinearLayout line=box(true);
        if(back){
            ImageView arrow=img(R.drawable.ic_back);arrow.setPadding(dp(7),dp(7),dp(7),dp(7));arrow.setContentDescription("Back to ideas");
            action(arrow,FAINT,24,0,this::home);line.addView(arrow,lp(dp(44),dp(44)));
        }else line.addView(img(R.drawable.brand),lp(dp(36),dp(34)));
        gap(line,8);line.addView(text(back?"Outing idea":"Kinweek",back?21:26,INK,true),weight());
        if(!back)line.addView(button("Community",TEAL,WHITE,()->online("")),lp(WRAP,WRAP));
        else{
            ImageView share=img(R.drawable.ic_share);share.setPadding(dp(11),dp(11),dp(11),dp(11));share.setContentDescription("Share this idea");
            action(share,FAINT,24,0,()->share(IDEAS[selection]));line.addView(share,lp(dp(44),dp(44)));
        }
        add(base,line,0);
    }
    FrameLayout frame(int res,boolean wide){
        FrameLayout frame=new FrameLayout(this);frame.setBackground(round(FAINT,20,0));frame.setClipToOutline(true);
        ImageView art=wide?new ImageView(this){
            @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
                super.onSizeChanged(w,h,oldw,oldh);
                float iw=getDrawable().getIntrinsicWidth(),ih=getDrawable().getIntrinsicHeight();
                float scale=Math.max(w/iw,h/ih);Matrix m=new Matrix();m.setScale(scale,scale);
                m.postTranslate((w-iw*scale)*(columns==1?.88f:.6f),(h-ih*scale)*.5f);setImageMatrix(m);
            }
        }:img(res);
        if(wide){art.setScaleType(ImageView.ScaleType.MATRIX);art.setImageResource(res);}else art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(art,new FrameLayout.LayoutParams(FILL,FILL));
        return frame;
    }
    void quick(LinearLayout line,int icon,String title,String path){
        LinearLayout group=box(false);group.setGravity(Gravity.CENTER);group.setPadding(dp(1),dp(11),dp(1),dp(11));
        group.addView(img(icon),lp(dp(24),dp(24)));TextView text=text(title,13,INK,true);text.setGravity(Gravity.CENTER);add(group,text,6);
        action(group,FAINT,15,0,()->online(path));line.addView(group,weight());
    }
    void home(){
        selection=-1;shell();header(false);
        FrameLayout hero=frame(R.drawable.weekend,true);
        View shade=new View(this);
        shade.setBackground(new GradientDrawable(columns==1?GradientDrawable.Orientation.BOTTOM_TOP:GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff072f32,0xbb052d2f,0x00000000}));
        hero.addView(shade,new FrameLayout.LayoutParams(FILL,FILL));
        LinearLayout message=box(false);
        message.setPadding(dp(21),dp(columns==1?93:43),dp(16),dp(22));
        add(message,text("Weekends are\nbetter together.",columns==1?31:40,WHITE,true),0);
        TextView go=button("Open community",CORAL,WHITE,()->online(""));
        LinearLayout.LayoutParams d=lp(WRAP,WRAP);d.topMargin=dp(17);message.addView(go,d);
        hero.addView(message,new FrameLayout.LayoutParams(FILL,WRAP,Gravity.BOTTOM));
        add(base,hero,15);
        LinearLayout shortcuts=box(true);
        quick(shortcuts,R.drawable.ic_users,"Families","#families");gap(shortcuts,7);
        quick(shortcuts,R.drawable.ic_calendar,"My plans","#plans");gap(shortcuts,7);
        quick(shortcuts,R.drawable.ic_chat,"Inbox","#inbox");gap(shortcuts,7);
        quick(shortcuts,R.drawable.ic_plus,"Create","?create=1");
        add(base,shortcuts,15);
        LinearLayout section=box(true);section.addView(text("Weekend ideas",22,INK,true),weight());
        TextView saved=button(savedOnly?"Show all":"Saved",savedOnly?TEAL:MINT,savedOnly?WHITE:TEAL,()->{savedOnly=!savedOnly;category=0;oldY=scroll.getScrollY();home();});
        section.addView(saved,lp(WRAP,WRAP));add(base,section,22);
        add(base,text("Your offline planner  ·  Suggested outings",14,MUTED,false),6);
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);
        filters=box(true);strip.addView(filters);add(base,strip,14);feed=box(false);add(base,feed,1);
        for(int i=0;i<TYPES.length;i++){
            final int n=i;if(i!=0)gap(filters,8);
            filters.addView(button(TYPES[i],WHITE,INK,()->{category=n;refresh();}),lp(WRAP,WRAP));
        }
        refresh();
        add(base,text("Saved ideas stay on this device. Open the community to see shared plans, meet approved families or manage your account.",14,MUTED,false),25);
        add(base,button("Community & privacy",FAINT,TEAL,()->online("#guidelines")),16);
        scroll.post(()->scroll.scrollTo(0,oldY));
        strip.post(()->strip.smoothScrollTo(Math.max(0,filters.getChildAt(2*category).getLeft()-dp(18)),0));
    }
    void refresh(){
        for(int i=0;i<TYPES.length;i++){
            TextView filter=(TextView)filters.getChildAt(i*2);boolean on=i==category;
            filter.setTextColor(on?WHITE:INK);filter.setBackground(round(on?TEAL:WHITE,28,on?0:LINE));filter.setSelected(on);
        }
        feed.removeAllViews();LinearLayout row=null;int count=0;
        for(int i=0;i<IDEAS.length;i++){
            Idea a=IDEAS[i];if((category>0&&a.kind!=category)||(savedOnly&&!liked(a)))continue;
            if(count%columns==0){row=box(true);row.setGravity(Gravity.TOP);add(feed,row,16);}else gap(row,15);
            row.addView(card(i),weight());count++;
        }
        while(count%columns!=0){gap(row,15);row.addView(new View(this),weight());count++;}
        if(count==0)add(feed,text("No saved ideas in this view. Tap the heart on an outing to save it here.",16,MUTED,false),24);
    }
    LinearLayout card(int index){
        Idea a=IDEAS[index];LinearLayout card=box(false);
        action(card,WHITE,20,LINE,()->{oldY=scroll.getScrollY();details(index);});
        FrameLayout image=frame(a.pic,false);card.addView(image,lp(FILL,dp(columns==1?180:185)));
        TextView label=text(TYPES[a.kind],13,INK,true);label.setBackground(round(WHITE,20,0));label.setPadding(dp(11),dp(7),dp(11),dp(7));
        FrameLayout.LayoutParams tag=new FrameLayout.LayoutParams(WRAP,WRAP,Gravity.START|Gravity.TOP);tag.setMargins(dp(12),dp(12),0,0);image.addView(label,tag);
        ImageView heart=img(R.drawable.ic_heart);heart.setPadding(dp(11),dp(11),dp(11),dp(11));
        heart.setContentDescription(liked(a)?"Remove from this device":"Save on this device");heart.setColorFilter(liked(a)?WHITE:INK);
        action(heart,liked(a)?CORAL:WHITE,24,0,()->{toggle(a);refresh();});
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.END);corner.setMargins(0,dp(9),dp(9),0);image.addView(heart,corner);
        LinearLayout details=box(false);details.setPadding(dp(16),dp(14),dp(16),dp(16));
        add(details,text(a.title,19,INK,true),0);add(details,text(a.place,15,MUTED,false),6);add(details,text(DATE.format(slot(a)),15,TEAL,true),5);
        add(card,details,0);return card;
    }
    void details(int index){
        selection=index;shell();header(true);Idea a=IDEAS[index];
        LinearLayout.LayoutParams pic=lp(FILL,dp(columns==1?208:280));pic.topMargin=dp(18);base.addView(frame(a.pic,false),pic);
        add(base,text(TYPES[a.kind]+"  ·  "+a.place,16,TEAL,true),20);
        add(base,text(a.title,26,INK,true),9);
        add(base,text(a.about,17,MUTED,false),14);
        add(base,text("Personal reminder · UAE time",16,INK,true),24);
        add(base,button(DATE.format(slot(a))+"   ·   Change",MINT,TEAL,()->changeTime(index)),10);
        add(base,text("This outing is a suggestion. A personal reminder does not reserve a place or publish an event.",14,MUTED,false),10);
        add(base,button("Add to my calendar",WHITE,TEAL,()->addEvent(a)),14);
        add(base,button(liked(a)?"Remove saved idea":"Save idea on this device",FAINT,TEAL,()->{toggle(a);details(index);}),10);
        add(base,button("Plan with other families",TEAL,WHITE,()->online("?idea=idea-"+a.key)),21);
        add(base,text("Select Host this idea in Kinweek and confirm the venue and time. Your profile needs approval first.",14,MUTED,false),11);
    }
}
