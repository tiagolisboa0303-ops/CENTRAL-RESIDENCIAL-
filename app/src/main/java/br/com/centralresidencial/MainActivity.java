package br.com.centralresidencial;

import android.app.Activity;
import android.app.KeyguardManager;
import android.widget.EditText;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Path;
import android.util.TypedValue;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int BG=0xff171512, CARD=0xe925211c, BORDER=0x997b6952, BRONZE=0xffd4aa73, CONTROL=0xff49382a;
    private static final int FG=0xfff5e9d8, MUTED=0xffc5b9a8, GREEN=0xff91df9e, YELLOW=0xffffc57d;
    private static final String PORTAL="https://www.auxsolcloud.com/#/index";
    private static final String SPOTIFY="com.spotify.music", SMART="com.tuya.smartlife";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService pool=Executors.newSingleThreadExecutor();
    private final ExecutorService securityPool=Executors.newSingleThreadExecutor();
    private SecurityBridge bridge;
    private SecurityBridge.Config securityConfig;
    private SecurityBridge.Snapshot securitySnapshot;
    private long securityRead=0;
    private static final long TUYA_POLL_MS=300000, TUYA_FRESH_MS=360000;
    private boolean securityBusy=false, disarmAuthPending=false;
    private SwitchGraphic switchGraphic;
    private TextView alarmLabel,sosBtn,sosStatus,securityStatus;
    private static final int DISARM_REQUEST=7301;
    private FrameLayout root;
    private ScrollView dash;
    private FrameLayout dashboardLayer;
    private LinearLayout dashboardPage, cards, solarCard, alarmCard, audioCard, audioBody, audioInfo, audioControls;
    private View heroSpace;
    private PowerGauge gauge;
    private WeatherGraphic weatherGraphic;
    private int lastWidthMode=-1, lastHeroHeight=-1, lastAudioMode=-1;
    private LinearLayout portalPanel;
    private WebView portal;
    private boolean portalVisible=false, portalStarted=false, running=false, hasSolar=false, weatherBusy=false, portalError=false;
    private long lastRead=0;
    private String lastPortalUpdate="", solarJS="";
    private TextView clock,date,weather,weatherStatus,power,day,month,total,solarStatus,capacity,track,artist,mediaStatus,play;
    private ImageView cover;
    private MediaController media;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("central",MODE_PRIVATE);
        bridge=new SecurityBridge(this);
        try{securityConfig=bridge.load();}catch(Exception ignored){securityConfig=null;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        try(InputStream input=getAssets().open("read-solar.js")){solarJS=readText(input);}catch(Exception ignored){}
        buildUi();
    }
    private static String readText(InputStream stream) throws java.io.IOException {
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        byte[] buffer=new byte[4096];int n;
        while((n=stream.read(buffer))!=-1){out.write(buffer,0,n);}
        return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable round(int color,int radius,int stroke){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));
        if(stroke!=0)bg.setStroke(dp(1),stroke);return bg;
    }
    private TextView label(String value,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false); if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void add(LinearLayout parent,View v,int height){parent.addView(v,new LinearLayout.LayoutParams(-1,height<0?height:dp(height)));}
    private void spacer(LinearLayout parent,int h){add(parent,new View(this),h);}
    private void weighted(LinearLayout row,View view,float weight){row.addView(view,new LinearLayout.LayoutParams(0,-2,weight));}
    private LinearLayout card(LinearLayout p,int color){
        LinearLayout l=column();l.setPadding(dp(11),dp(7),dp(11),dp(7));l.setBackground(round(color,14,BORDER));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(6);p.addView(l,params);return l;
    }
    private TextView button(String txt,int color,Runnable action){
        TextView v=label(txt,12,FG,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(42));v.setPadding(dp(6),dp(5),dp(6),dp(5));
        v.setBackground(round(color,10,0));v.setOnClickListener(w->action.run());v.setFocusable(true);v.setClickable(true);return v;
    }
    private TextView compactButton(String text,Runnable action){TextView v=button(text,CONTROL,action);v.setMinHeight(dp(34));return v;}
    private TextView heading(String text){
        TextView t=label(text,12,BRONZE,true);t.setLetterSpacing(.06f);return t;
    }
    private void autoSize(TextView view,int min,int max){
        view.setMaxLines(1);view.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,TypedValue.COMPLEX_UNIT_SP);
    }
    private void buildUi(){
        root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
        portalPanel=column();portalPanel.setBackgroundColor(BG);root.addView(portalPanel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout webBar=row();webBar.setPadding(dp(8),dp(4),dp(8),dp(4));
        weighted(webBar,button("‹ Painel",CONTROL,()->{readSolar();showDashboard();}),1);
        weighted(webBar,label("  AUXSOL · Portal oficial",13,FG,true),2);add(portalPanel,webBar,52);
        portal=new WebView(this);portalPanel.addView(portal,new LinearLayout.LayoutParams(-1,0,1));configurePortal();

        dashboardLayer=new FrameLayout(this);dashboardLayer.setBackgroundColor(BG);root.addView(dashboardLayer,new FrameLayout.LayoutParams(-1,-1));
        dashboardLayer.addView(new ResidenceBackdrop(),new FrameLayout.LayoutParams(-1,-1));
        dash=new ScrollView(this);dash.setFillViewport(true);dash.setClipToPadding(false);dash.setVerticalScrollBarEnabled(false);
        dashboardLayer.addView(dash,new FrameLayout.LayoutParams(-1,-1));
        dashboardPage=column();dashboardPage.setPadding(dp(11),dp(12),dp(11),dp(6));dash.addView(dashboardPage,new ScrollView.LayoutParams(-1,-2));
        TextView name=heading("CENTRAL RESIDENCIAL");name.setTextSize(15);name.setLetterSpacing(.095f);
        add(dashboardPage,name,-2);spacer(dashboardPage,8);
        LinearLayout header=row();header.setGravity(Gravity.TOP);
        LinearLayout left=column();clock=label("--:--",46,FG,true);clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));autoSize(clock,23,50);
        add(left,clock,60);date=label("",11,FG,false);add(left,date,-2);weighted(header,left,1.27f);
        LinearLayout right=column();right.setGravity(Gravity.END);
        LinearLayout climateRow=row();climateRow.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        weatherGraphic=new WeatherGraphic();climateRow.addView(weatherGraphic,new LinearLayout.LayoutParams(dp(32),dp(38)));
        weather=label("— °C",37,FG,true);weather.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);weather.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));autoSize(weather,18,38);
        weighted(climateRow,weather,1);add(right,climateRow,60);
        weatherStatus=label("Anápolis · aguardando",11,FG,false);weatherStatus.setGravity(Gravity.END);add(right,weatherStatus,-2);
        weighted(header,right,1);add(dashboardPage,header,-2);heroSpace=new View(this);add(dashboardPage,heroSpace,24);

        cards=column();add(dashboardPage,cards,-2);
        solarCard=card(cards,CARD);
        LinearLayout solarHeader=row();weighted(solarHeader,heading("ENERGIA SOLAR"),1);
        solarHeader.addView(compactButton("Conectar",this::openPortal));add(solarCard,solarHeader,-2);
        LinearLayout solarBody=row();
        FrameLayout dial=new FrameLayout(this);
        gauge=new PowerGauge();dial.addView(gauge,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout dialValues=column();dialValues.setGravity(Gravity.CENTER);dialValues.setPadding(dp(9),0,dp(9),0);
        power=label("— kW",19,FG,true);power.setGravity(Gravity.CENTER);autoSize(power,11,19);add(dialValues,power,28);
        TextView powerTitle=label("Potência atual",9,MUTED,false);powerTitle.setGravity(Gravity.CENTER);add(dialValues,powerTitle,-2);
        dial.addView(dialValues,new FrameLayout.LayoutParams(-1,-1));solarBody.addView(dial,new LinearLayout.LayoutParams(dp(91),dp(91)));
        LinearLayout solarValues=column();solarValues.setPadding(dp(9),0,0,0);
        add(solarValues,label("Hoje",10,MUTED,false),-2);day=label("— kWh",22,FG,true);autoSize(day,13,23);add(solarValues,day,30);
        month=label("Mês: —",14,FG,true);add(solarValues,month,-2);weighted(solarBody,solarValues,1);add(solarCard,solarBody,-2);
        LinearLayout solarDetails=row();total=label("Total: —",10,MUTED,false);capacity=label("Inversor nominal: 3 kW",10,MUTED,false);weighted(solarDetails,total,1);weighted(solarDetails,capacity,1.2f);add(solarCard,solarDetails,-2);
        spacer(solarCard,5);solarStatus=label("Não conectado · abra o portal",10,YELLOW,false);add(solarCard,solarStatus,-2);

        alarmCard=card(cards,CARD);
        LinearLayout securityHeader=row();weighted(securityHeader,heading("SEGURANÇA"),1);securityHeader.addView(compactButton("Smart Life",()->openApp(SMART)));add(alarmCard,securityHeader,-2);
        LinearLayout securityControls=row();
        LinearLayout alarm=column();alarm.setGravity(Gravity.CENTER);switchGraphic=new SwitchGraphic();
        switchGraphic.setContentDescription("Alarme: estado desconhecido, integração pendente");switchGraphic.setOnClickListener(v->securityClick(false));alarm.addView(switchGraphic,new LinearLayout.LayoutParams(-1,dp(52)));
        alarmLabel=label("Alarme · não verificado",11,MUTED,false);alarmLabel.setGravity(Gravity.CENTER);add(alarm,alarmLabel,-2);weighted(securityControls,alarm,1.5f);
        LinearLayout sos=column();sos.setGravity(Gravity.CENTER);
        sosBtn=button("SOS",0xff9a322e,()->securityClick(true));sosBtn.setTextSize(17);sos.addView(sosBtn,new LinearLayout.LayoutParams(dp(83),dp(48)));
        sosStatus=label("Sirene · pendente",10,MUTED,false);sosStatus.setGravity(Gravity.CENTER);add(sos,sosStatus,-2);weighted(securityControls,sos,1);add(alarmCard,securityControls,-2);
        spacer(alarmCard,4);securityStatus=label("Configure a conexão Tuya em Ajustes.",10,YELLOW,false);securityStatus.setOnClickListener(v->{if(securityConfig==null)configureSecurity();else securityRefresh();});add(alarmCard,securityStatus,-2);

        audioCard=card(cards,CARD);
        LinearLayout audioHeader=row();weighted(audioHeader,heading("SPOTIFY"),1);audioHeader.addView(compactButton("Abrir",()->openApp(SPOTIFY)));add(audioCard,audioHeader,-2);
        audioBody=row();audioInfo=row();cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.setBackground(round(0xff574538,7,0));cover.setContentDescription("Capa do álbum");
        audioInfo.addView(cover,new LinearLayout.LayoutParams(dp(43),dp(43)));
        LinearLayout labels=column();labels.setPadding(dp(8),0,0,0);
        track=label("Nenhuma faixa",14,FG,true);track.setSingleLine(true);track.setEllipsize(android.text.TextUtils.TruncateAt.END);
        artist=label("Abra o Spotify",11,MUTED,false);artist.setSingleLine(true);artist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        add(labels,track,-2);spacer(labels,3);add(labels,artist,-2);weighted(audioInfo,labels,1);audioBody.addView(audioInfo,new LinearLayout.LayoutParams(0,-2,1));
        audioControls=row();TextView prev=button("⏮",BG,()->transport(0));prev.setTextSize(18);prev.setContentDescription("Faixa anterior");weighted(audioControls,prev,1);
        play=button("▶",CONTROL,()->transport(1));play.setTextSize(22);play.setTextColor(BRONZE);play.setContentDescription("Reproduzir ou pausar");weighted(audioControls,play,1);
        TextView next=button("⏭",BG,()->transport(2));next.setTextSize(18);next.setContentDescription("Próxima faixa");weighted(audioControls,next,1);audioBody.addView(audioControls,new LinearLayout.LayoutParams(dp(135),dp(44)));add(audioCard,audioBody,-2);
        mediaStatus=label("Permitir mídia · toque para autorizar",10,MUTED,false);mediaStatus.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));add(audioCard,mediaStatus,-2);

        LinearLayout foot=row();weighted(foot,label("CENTRAL  ·  0.3.0",9,MUTED,true),1);foot.addView(button("⚙  Ajustes",CONTROL,this::settings));add(dashboardPage,foot,-2);
        dashboardLayer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->adjustDashboard(r-l,b-t));
    }
    private void adjustDashboard(int width,int height){
        if(width<=0||height<=0)return;
        float density=getResources().getDisplayMetrics().density;
        int w=(int)(width/density),h=(int)(height/density);
        int mode=DashboardMetrics.wide(w)?1:0;
        if(mode!=lastWidthMode){
            lastWidthMode=mode;cards.setOrientation(mode==1?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            for(int i=0;i<cards.getChildCount();i++){
                View card=cards.getChildAt(i);
                LinearLayout.LayoutParams lp=mode==1?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
                lp.bottomMargin=dp(6);lp.rightMargin=mode==1&&i<cards.getChildCount()-1?dp(8):0;card.setLayoutParams(lp);
            }
        }
        int audioMode=DashboardMetrics.inlineAudio(w)?1:0;
        if(audioMode!=lastAudioMode){
            lastAudioMode=audioMode;audioBody.setOrientation(audioMode==1?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            audioInfo.setLayoutParams(audioMode==1?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2));
            audioControls.setLayoutParams(new LinearLayout.LayoutParams(audioMode==1?dp(135):-1,dp(44)));
        }
        int space=DashboardMetrics.heroSpace(w,h);
        if(space!=lastHeroHeight){lastHeroHeight=space;heroSpace.getLayoutParams().height=dp(space);heroSpace.requestLayout();}
    }
    private final class ResidenceBackdrop extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Bitmap bitmap;
        ResidenceBackdrop(){super(MainActivity.this);Bitmap image=null;
            try(InputStream input=getAssets().open("residence_background.jpg")){image=BitmapFactory.decodeStream(input);}catch(Exception ignored){}
            bitmap=image;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();c.drawColor(BG);
            if(bitmap!=null&&w>0&&h>0){
                float scale=Math.max(w/bitmap.getWidth(),h/bitmap.getHeight());
                float bw=bitmap.getWidth()*scale,bh=bitmap.getHeight()*scale;
                float x=(w-bw)/2,y=Math.min(0,(h-bh)*.18f);
                c.drawBitmap(bitmap,null,new RectF(x,y,x+bw,y+bh),paint);
                paint.setShader(new LinearGradient(0,0,0,h,new int[]{0x6a100e0b,0x20100e0b,0xb0161310,0xf0171512},new float[]{0,.30f,.68f,1},Shader.TileMode.CLAMP));
                c.drawRect(0,0,w,h,paint);paint.setShader(null);
            }
        }
    }
    private final class PowerGauge extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float fraction=-1;
        PowerGauge(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void setPower(String value){
            fraction=DashboardMetrics.powerFraction(value);invalidate();
        }
        @Override protected void onDraw(Canvas c){
            float inset=dp(6);RectF r=new RectF(inset,inset,getWidth()-inset,getHeight()-inset);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(5));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(0xff554536);c.drawArc(r,-90,360,false,p);
            if(fraction>=0){p.setColor(BRONZE);c.drawArc(r,-90,360*fraction,false,p);}p.setStyle(Paint.Style.FILL);
        }
    }
    private final class WeatherGraphic extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private int code=-1;
        WeatherGraphic(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void setCode(int c){code=c;invalidate();}
        @Override protected void onDraw(Canvas canvas){
            if(code<0)return;
            canvas.save();float scale=Math.min(getWidth()/48f,getHeight()/48f);canvas.translate((getWidth()-48*scale)/2,(getHeight()-48*scale)/2);canvas.scale(scale,scale);
            p.setColor(BRONZE);p.setStrokeWidth(2.6f);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);
            if(code<=2){canvas.drawCircle(24,18,9,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;canvas.drawLine(24+(float)Math.cos(a)*13,18+(float)Math.sin(a)*13,24+(float)Math.cos(a)*17,18+(float)Math.sin(a)*17,p);}}
            if(code>0){
                p.setStyle(Paint.Style.FILL);p.setColor(0xff28221b);Path cloud=new Path();cloud.moveTo(9,35);cloud.cubicTo(2,34,3,24,12,24);cloud.cubicTo(14,15,26,15,29,24);cloud.cubicTo(42,20,47,35,37,35);cloud.close();canvas.drawPath(cloud,p);
                p.setStyle(Paint.Style.STROKE);p.setColor(BRONZE);canvas.drawPath(cloud,p);
                if(code>=51){canvas.drawLine(16,40,13,45,p);canvas.drawLine(26,40,23,45,p);canvas.drawLine(36,40,33,45,p);}
            }
            p.setStyle(Paint.Style.FILL);canvas.restore();
        }
    }

    private final class SwitchGraphic extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        SwitchGraphic(){super(MainActivity.this);setFocusable(true);setClickable(true);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=Math.min(getWidth()/170f,getHeight()/66f); c.save();c.translate((getWidth()-170*scale)/2,(getHeight()-66*scale)/2);c.scale(scale,scale);
            int state=freshSecurity()?securitySnapshot.alarm():-1;
            p.setShader(new LinearGradient(0,10,0,56,state==1?new int[]{0xff1c542b,0xff329750}:new int[]{0xff302b26,0xff665747},null,Shader.TileMode.CLAMP));c.drawRoundRect(new RectF(3,11,167,55),22,22,p);p.setShader(null);p.setColor(state==1?0xff90e5a0:BRONZE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);c.drawRoundRect(new RectF(3,11,167,55),22,22,p);p.setStyle(Paint.Style.FILL);
            p.setShader(null);p.setColor(Color.WHITE);p.setTextSize(14);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);c.drawText(state==1?"ON":state==0?"OFF":state==2?"PARCIAL":"—",state==1?47:117,38,p);
            p.setShader(new LinearGradient(5,0,64,66,new int[]{0xff8b5d35,0xffeed0a3,0xff9f6b3a,0xffc69a64},null,Shader.TileMode.CLAMP));c.drawCircle(state==1?135:35,33,29,p);p.setShader(null);p.setColor(0xffe8c89c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);c.drawCircle(state==1?135:35,33,28,p);p.setStyle(Paint.Style.FILL);c.restore();
        }
    }
    private boolean freshSecurity(){return securitySnapshot!=null&&android.os.SystemClock.elapsedRealtime()-securityRead<TUYA_FRESH_MS;}
    private void renderSecurity(String note){
        boolean valid=freshSecurity();int state=valid?securitySnapshot.alarm():-1;
        alarmLabel.setText(state==1?"Alarme · armado":state==0?"Alarme · desarmado":state==2?"Alarme · parcial":"Alarme · não verificado");
        alarmLabel.setTextColor(state==1?GREEN:state==2?YELLOW:MUTED);
        boolean siren=valid&&securitySnapshot.on[5];
        sosBtn.setText(siren?"PARAR":"SOS");sosStatus.setText(valid?(siren?"Sirene · ligada":"Sirene · desligada"):"Sirene · não verificada");
        switchGraphic.setContentDescription(alarmLabel.getText());switchGraphic.invalidate();
        securityStatus.setText(note);securityStatus.setTextColor(valid?MUTED:YELLOW);
    }
    private void securityRefresh(){
        if(securityConfig==null||securityBusy||disarmAuthPending)return;
        SecurityBridge.Config config=securityConfig;securityBusy=true;
        securityPool.execute(()->{
            SecurityBridge.Snapshot result=null;String problem="";try{result=SecurityBridge.read(config);}catch(Exception e){problem=SecurityBridge.safeError(e);}
            final SecurityBridge.Snapshot snapshot=result;final String error=problem;
            handler.post(()->{if(isDestroyed())return;securityBusy=false;if(securityConfig!=config)return;
                securitySnapshot=snapshot;securityRead=android.os.SystemClock.elapsedRealtime();
                renderSecurity(snapshot==null?error+" · comandos bloqueados":"Tuya · "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date())+" · toque para atualizar");
            });
        });
    }
    private void securityClick(boolean siren){
        if(securityBusy){Toast.makeText(this,"Aguarde a verificação.",Toast.LENGTH_SHORT).show();return;}
        if(!freshSecurity()||securityConfig==null){
            new AlertDialog.Builder(this).setTitle("Estado não verificado").setMessage("Comandos bloqueados. Atualize a leitura Tuya ou use o Smart Life.")
                .setPositiveButton("Smart Life",(d,w)->openApp(SMART)).setNeutralButton(securityConfig==null?"Configurar":"Atualizar",(d,w)->{if(securityConfig==null)configureSecurity();else securityRefresh();}).setNegativeButton("Cancelar",null).show();return;
        }
        if(!siren&&securitySnapshot.alarm()==2){
            new AlertDialog.Builder(this).setTitle("Alarme parcialmente armado").setItems(new String[]{"Armar cinco setores","Desarmar cinco setores"},(d,i)->confirmSecurity(false,i==0)).show();return;
        }
        confirmSecurity(siren,siren?!securitySnapshot.on[5]:securitySnapshot.alarm()!=1);
    }
    private void confirmSecurity(boolean siren,boolean desired){
        String action=siren?(desired?"Acionar sirene SOS":"Desligar sirene"):(desired?"Armar cinco setores":"Desarmar cinco setores");
        new AlertDialog.Builder(this).setTitle(action).setMessage(siren?"Somente o canal independente da sirene será comandado.":"Somente os cinco setores validados serão comandados; a sirene não será alterada.")
            .setPositiveButton("Confirmar",(d,w)->{
                if(!siren&&!desired){
                    KeyguardManager km=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
                    Intent auth=km.createConfirmDeviceCredentialIntent("Desarmar alarme","Confirme o bloqueio de tela do tablet.");
                    if(auth==null){Toast.makeText(this,"Configure um bloqueio de tela ou use Smart Life.",Toast.LENGTH_LONG).show();return;}
                    disarmAuthPending=true;startActivityForResult(auth,DISARM_REQUEST);
                }else sendSecurity(siren,desired);
            }).setNegativeButton("Cancelar",null).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==DISARM_REQUEST){disarmAuthPending=false;if(result==RESULT_OK)sendSecurity(false,false);}
    }
    private void sendSecurity(boolean siren,boolean desired){
        if(securityBusy||securityConfig==null||!freshSecurity()){Toast.makeText(this,"Estado não verificado. Nenhum comando enviado.",Toast.LENGTH_LONG).show();return;}
        SecurityBridge.Config config=securityConfig;securityBusy=true;securitySnapshot=null;renderSecurity("Aguardando confirmação do equipamento…");
        securityPool.execute(()->{
            SecurityBridge.Snapshot result=null;String problem="";try{result=SecurityBridge.command(config,siren,desired);}catch(Exception e){problem=SecurityBridge.safeError(e);}
            final SecurityBridge.Snapshot snapshot=result;final String error=problem;
            handler.post(()->{if(isDestroyed())return;securityBusy=false;if(securityConfig!=config)return;
                securitySnapshot=snapshot;securityRead=android.os.SystemClock.elapsedRealtime();
                renderSecurity(snapshot!=null&&snapshot.matches(siren,desired)?"Tuya informou o estado solicitado · toque para atualizar":(snapshot==null?error+" · confira no Smart Life":"Resultado parcial · confira no Smart Life"));
            });
        });
    }
    private void configureSecurity(){
        if(securityBusy||disarmAuthPending){Toast.makeText(this,"Aguarde a consulta.",Toast.LENGTH_SHORT).show();return;}
        ScrollView scroll=new ScrollView(this);LinearLayout form=column();form.setPadding(dp(14),dp(8),dp(14),dp(8));scroll.addView(form);
        form.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        add(form,label("Tuya Cloud · projeto pessoal. Digite apenas no seu tablet. Não compartilhe o Access Secret. O dispositivo deve estar on-line; a validação não envia comandos.",12,FG,false),-2);
        android.widget.RadioGroup region=new android.widget.RadioGroup(this);
        android.widget.RadioButton west=new android.widget.RadioButton(this),east=new android.widget.RadioButton(this);
        west.setId(View.generateViewId());east.setId(View.generateViewId());
        west.setText("América Ocidental (Western)");east.setText("América Oriental (Eastern)");
        region.addView(west);region.addView(east);region.check(west.getId());add(form,region,-2);
        EditText client=new EditText(this);client.setHint("Access ID / Client ID");client.setSingleLine();
        client.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(form,client,-2);
        EditText secret=new EditText(this);secret.setHint("Access Secret (privado)");secret.setSingleLine();
        secret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);secret.setTransformationMethod(PasswordTransformationMethod.getInstance());add(form,secret,-2);
        EditText device=new EditText(this);device.setHint("ID virtual do alarme (Device ID)");device.setSingleLine();
        device.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(form,device,-2);
        add(form,label("Configuração local cifrada. As consultas automáticas ocorrem a cada 5 min enquanto a central estiver aberta; verifique a cota e validade do seu plano Tuya. Não distribua as chaves do projeto.",11,MUTED,false),-2);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Smart Life / Tuya Cloud").setView(scroll).setPositiveButton("Validar leitura",null).setNegativeButton("Cancelar",null).create();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                SecurityBridge.Config candidate=new SecurityBridge.Config(region.getCheckedRadioButtonId()==west.getId(),client.getText().toString(),secret.getText().toString(),device.getText().toString());
                secret.setText("");dialog.dismiss();securityBusy=true;securitySnapshot=null;renderSecurity("Validando somente leitura…");
                securityPool.execute(()->{
                    SecurityBridge.Snapshot result=null;String problem="";try{result=SecurityBridge.read(candidate);}catch(Exception e){problem=SecurityBridge.safeError(e);}
                    final SecurityBridge.Snapshot snap=result;final String error=problem;
                    handler.post(()->{if(isDestroyed())return;securityBusy=false;
                        if(snap==null){renderSecurity(error+" · comandos bloqueados");new AlertDialog.Builder(this).setTitle("Não conectado").setMessage(error+". Confira região, credenciais, permissão IoT Core, validade do plano e relógio automático do tablet.").setPositiveButton("OK",null).show();return;}
                        securityBusy=true;
                        StringBuilder report=new StringBuilder("Dispositivo: ").append(snap.deviceName).append("\nConfirme que é seu alarme e que os estados correspondem aos do Smart Life. Nenhum comando foi enviado.\n\n");
                        for(int i=0;i<6;i++)report.append(i==5?"SIRENE":("SETOR "+(i+1))).append(" · ").append(snap.names[i]).append(": ").append(snap.on[i]?"ON":"OFF").append("\n");
                        report.append("\nAutorize somente se você já confirmou que switch_1 a switch_5 são os setores e switch_6 é exclusivamente a sirene.");
                        new AlertDialog.Builder(this).setTitle("Conferir mapeamento").setMessage(report.toString()).setPositiveButton("Confirmo e autorizo",(d,w)->{
                            securityBusy=false;try{bridge.save(candidate);securityConfig=candidate;securitySnapshot=snap;securityRead=android.os.SystemClock.elapsedRealtime();renderSecurity("Tuya autorizada · toque para atualizar");}
                            catch(Exception e){renderSecurity("Não foi possível guardar a autorização local.");}
                        }).setNegativeButton("Cancelar",(d,w)->securityBusy=false).setOnCancelListener(d->securityBusy=false).show();
                    });
                });
            }catch(Exception e){Toast.makeText(this,"Confira Access ID, Access Secret e Device ID.",Toast.LENGTH_LONG).show();}
        });
    }
    private void settings(){
        new AlertDialog.Builder(this).setTitle("Configurações").setItems(new String[]{"AUXSOL: conectar / escolher usina","AUXSOL: atualizar agora","AUXSOL: encerrar sessão local","Spotify: permissão de mídia","Brilho da central","Sobre esta versão","Smart Life: configurar / validar","Smart Life: remover autorização local","Smart Life: atualizar estado agora"},(d,i)->{
            if(i==0)openPortal();
            if(i==1){if(portalStarted&&hasSolar){solarStatus.setText("Atualizando portal…");portal.reload();}else openPortal();}
            if(i==2)new AlertDialog.Builder(this).setTitle("Encerrar sessão AUXSOL neste aplicativo?").setMessage("As credenciais e sessões do navegador externo não serão alteradas.").setPositiveButton("Encerrar",(a,b)->{CookieManager.getInstance().removeAllCookies(ok->{CookieManager.getInstance().flush();portal.clearHistory();portal.getSettings().setDomStorageEnabled(false);portal.getSettings().setDomStorageEnabled(true);android.webkit.WebStorage.getInstance().deleteAllData();portal.loadUrl("about:blank");});portalStarted=false;hasSolar=false;lastRead=0;clearSolar();prefs.edit().remove("portalStarted").apply();}).setNegativeButton("Cancelar",null).show();
            if(i==3)startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            if(i==4)new AlertDialog.Builder(this).setTitle("Brilho (apenas nesta janela)").setItems(new String[]{"Automático","30%","60%","100%"},(a,b)->{float[] vals={-1f,.3f,.6f,1f};prefs.edit().putFloat("brightness",vals[b]).apply();applyBrightness();}).show();
            if(i==5)new AlertDialog.Builder(this).setTitle("Central Residencial 0.3.0").setMessage("Painel Premium · Android 9+. Câmeras: Hik-Connect em tela dividida. Solar: leitura experimental dos valores visíveis do portal. Segurança: Smart Life via Tuya Cloud, bloqueada até validação. Clima: Open-Meteo.").setPositiveButton("OK",null).show();
            if(i==6)configureSecurity();
            if(i==7&&!securityBusy)new AlertDialog.Builder(this).setTitle("Remover autorização local?").setMessage("Nenhum comando será enviado. Se não utilizar mais este projeto, revogue ou renove suas chaves na Tuya.").setPositiveButton("Remover",(a,b)->{bridge.clear();securityConfig=null;securitySnapshot=null;renderSecurity("Configure a conexão autorizada em Ajustes.");}).setNegativeButton("Cancelar",null).show();
            if(i==8){if(securityConfig==null)configureSecurity();else securityRefresh();}
        }).show();
    }
    private void applyBrightness(){WindowManager.LayoutParams p=getWindow().getAttributes();p.screenBrightness=prefs.getFloat("brightness",-1);getWindow().setAttributes(p);}
    private void openApp(String pkg){
        Intent intent=getPackageManager().getLaunchIntentForPackage(pkg);
        if(intent==null){Toast.makeText(this,"Instale o aplicativo oficial: "+(pkg.equals(SPOTIFY)?"Spotify":"Smart Life"),Toast.LENGTH_LONG).show();return;}
        try{startActivity(intent);}catch(Exception e){Toast.makeText(this,"Não foi possível abrir o aplicativo.",Toast.LENGTH_SHORT).show();}
    }

    private static boolean portalUrl(String url){
        try{Uri u=Uri.parse(url);return "https".equalsIgnoreCase(u.getScheme())&&"www.auxsolcloud.com".equalsIgnoreCase(u.getHost());}catch(Exception e){return false;}
    }
    private void configurePortal(){
        portal.getSettings().setCacheMode(android.webkit.WebSettings.LOAD_DEFAULT);
        portal.getSettings().setJavaScriptEnabled(true);portal.getSettings().setDomStorageEnabled(true);
        portal.getSettings().setAllowFileAccess(false);portal.getSettings().setAllowContentAccess(false);
        portal.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);portal.getSettings().setSafeBrowsingEnabled(true);
        portal.getSettings().setUseWideViewPort(true);portal.getSettings().setLoadWithOverviewMode(true);
        portal.getSettings().setBuiltInZoomControls(true);portal.getSettings().setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(portal,false);
        portal.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                if(!req.isForMainFrame())return false;
                if(portalUrl(req.getUrl().toString()))return false;
                Toast.makeText(MainActivity.this,"Link externo não aberto dentro da central.",Toast.LENGTH_SHORT).show();return true;
            }
            @Override public void onPageStarted(WebView w,String url,Bitmap favicon){portalError=false;}
            @Override public void onPageFinished(WebView w,String url){if(portalUrl(url)&&!portalError){CookieManager.getInstance().flush();handler.postDelayed(()->readSolar(),1600);}}
            @Override public void onReceivedError(WebView w,WebResourceRequest req,WebResourceError err){if(req.isForMainFrame()){portalError=true;solarStatus.setText("Portal indisponível · dados podem estar antigos");solarStatus.setTextColor(YELLOW);}}
        });
    }
    private void openPortal(){
        portalVisible=true;portalPanel.bringToFront();portalPanel.setVisibility(View.VISIBLE);
        if(!portalStarted){portalStarted=true;prefs.edit().putBoolean("portalStarted",true).apply();portal.loadUrl(PORTAL);}
    }
    private void showDashboard(){CookieManager.getInstance().flush();portalVisible=false;dashboardLayer.bringToFront();dashboardLayer.setVisibility(View.VISIBLE);}
    private void clearSolar(){gauge.setPower("");power.setText("— kW");day.setText("— kWh");month.setText("Mês: —");total.setText("Total: —");capacity.setText("Inversor nominal: 3 kW");solarStatus.setText("Não conectado · abra o portal");solarStatus.setTextColor(YELLOW);}
    private void readSolar(){
        if(!portalStarted||portalError||solarJS.isEmpty())return;
        String url=portal.getUrl();if(!portalUrl(url==null?"":url))return;
        if(url.contains("#/login")){hasSolar=false;solarStatus.setText("Sessão necessária · conecte-se no portal");solarStatus.setTextColor(YELLOW);return;}
        portal.evaluateJavascript(solarJS,value->{
            try{
                Object parsed=new JSONTokener(value).nextValue();if(!(parsed instanceof JSONObject)){if(!hasSolar){solarStatus.setText("Abra a usina no portal e volte ao painel");solarStatus.setTextColor(YELLOW);}return;}
                JSONObject j=(JSONObject)parsed;
                power.setText(j.getString("power")+" kW");gauge.setPower(j.getString("power"));day.setText(j.getString("day")+" kWh");
                month.setText("Mês: "+j.getString("month")+" kWh");
                total.setText("Total: "+j.optString("total","—")+" "+j.optString("totalUnit"));
                if(!j.optString("capacity").isEmpty())capacity.setText("Instalada: "+j.getString("capacity")+" kWp · INV 3 kW");
                lastPortalUpdate=j.optString("last","");lastRead=System.currentTimeMillis();hasSolar=true;updateSolarStatus();
            }catch(Exception e){solarStatus.setText("Leitura não confirmada · verifique o portal");solarStatus.setTextColor(YELLOW);}
        });
    }
    private void updateSolarStatus(){
        if(!hasSolar||lastRead==0||portalError)return;
        long age=(System.currentTimeMillis()-lastRead)/1000;
        String at=new SimpleDateFormat("HH:mm:ss",new Locale("pt","BR")).format(new Date(lastRead));
        if(age>360){solarStatus.setText("Dados antigos · leitura "+at);solarStatus.setTextColor(YELLOW);}
        else {solarStatus.setText("Leitura "+at+(lastPortalUpdate.isEmpty()?" · idade da fonte não informada":" · fonte: "+lastPortalUpdate));solarStatus.setTextColor(lastPortalUpdate.isEmpty()?MUTED:GREEN);}
    }

    private void findMedia(){
        try{
            MediaSessionManager manager=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> controllers=manager.getActiveSessions(new ComponentName(this,MediaListener.class));
            media=null;for(MediaController c:controllers){if(SPOTIFY.equals(c.getPackageName())){media=c;break;}}
            if(media==null){track.setText("Spotify");artist.setText("Inicie a reprodução no aplicativo");mediaStatus.setText("Nenhuma sessão ativa");cover.setImageDrawable(null);play.setText("▶");return;}
            MediaMetadata md=media.getMetadata();if(md!=null){track.setText(md.getString(MediaMetadata.METADATA_KEY_TITLE));artist.setText(md.getString(MediaMetadata.METADATA_KEY_ARTIST));Bitmap b=md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);if(b==null)b=md.getBitmap(MediaMetadata.METADATA_KEY_ART);cover.setImageBitmap(b);}
            PlaybackState state=media.getPlaybackState();play.setText(state!=null&&state.getState()==PlaybackState.STATE_PLAYING?"Ⅱ":"▶");mediaStatus.setText("Sessão Spotify conectada");
        }catch(SecurityException e){media=null;mediaStatus.setText("Autorize o acesso às notificações para controlar a mídia");}
        catch(Exception e){media=null;mediaStatus.setText("Sessão de mídia indisponível");}
    }
    private void transport(int action){
        findMedia();if(media==null){openApp(SPOTIFY);return;}
        try{MediaController.TransportControls t=media.getTransportControls();if(action==0)t.skipToPrevious();else if(action==2)t.skipToNext();else{PlaybackState s=media.getPlaybackState();if(s!=null&&s.getState()==PlaybackState.STATE_PLAYING)t.pause();else t.play();}}catch(Exception e){Toast.makeText(this,"Comando indisponível",Toast.LENGTH_SHORT).show();}
    }
    private void weatherRefresh(){
        if(weatherBusy)return;weatherBusy=true;
        pool.execute(()->{
            HttpURLConnection connection=null;
            try{
                URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude=-16.33&longitude=-48.95&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=America%2FSao_Paulo&forecast_days=1");
                connection=(HttpURLConnection)url.openConnection();connection.setConnectTimeout(10000);connection.setReadTimeout(10000);
                String data;try(InputStream stream=connection.getInputStream()){data=readText(stream);}
                JSONObject object=new JSONObject(data),current=object.getJSONObject("current"),daily=object.getJSONObject("daily");
                long temp=Math.round(current.getDouble("temperature_2m"));int code=current.getInt("weather_code");
                int rain=daily.getJSONArray("precipitation_probability_max").optInt(0,-1);
                String desc=code==0?"Céu limpo":code<=3?"Nublado":code<=48?"Neblina":code>=95?"Trovoadas":"Chuva possível";
                handler.post(()->{if(!isDestroyed()){weather.setText(temp+"°C");weatherGraphic.setCode(code);weatherStatus.setText("Anápolis · "+desc+(rain>=0?" · "+rain+"% chuva":""));}});
            }catch(Exception e){handler.post(()->{if(!isDestroyed()){weatherStatus.setText("Clima indisponível · tentar novamente");weatherGraphic.setCode(-1);}});}
            finally{if(connection!=null)connection.disconnect();handler.post(()->weatherBusy=false);}
        });
    }
    private final Runnable timeLoop=new Runnable(){public void run(){if(!running)return;Date now=new Date();clock.setText(new SimpleDateFormat("HH:mm",new Locale("pt","BR")).format(now));date.setText(new SimpleDateFormat("EEEE, dd/MM/yyyy",new Locale("pt","BR")).format(now));updateSolarStatus();if(securitySnapshot!=null&&!freshSecurity()){securitySnapshot=null;renderSecurity("Estado expirado · comandos bloqueados");}handler.postDelayed(this,1000);}};
    private final Runnable mediaLoop=new Runnable(){public void run(){if(!running)return;findMedia();handler.postDelayed(this,2500);}};
    private final Runnable solarReadLoop=new Runnable(){public void run(){if(!running)return;readSolar();handler.postDelayed(this,15000);}};
    private final Runnable solarRefreshLoop=new Runnable(){public void run(){if(!running)return;if(portalStarted&&hasSolar&&!portalVisible&&!portalError&&portalUrl(portal.getUrl())&&!portal.getUrl().contains("#/login"))portal.reload();handler.postDelayed(this,300000);}};
    private final Runnable securityLoop=new Runnable(){public void run(){if(!running)return;if(!securityBusy&&securityConfig!=null)securityRefresh();handler.postDelayed(this,TUYA_POLL_MS);}};
    private final Runnable weatherLoop=new Runnable(){public void run(){if(!running)return;weatherRefresh();handler.postDelayed(this,900000);}};
    @Override protected void onStart(){super.onStart();running=true;applyBrightness();handler.post(timeLoop);handler.post(mediaLoop);handler.post(solarReadLoop);handler.postDelayed(solarRefreshLoop,300000);handler.post(weatherLoop);handler.post(securityLoop);
        if(!portalStarted&&prefs.getBoolean("portalStarted",false)){portalStarted=true;portal.loadUrl(PORTAL);}
    }
    @Override protected void onStop(){running=false;handler.removeCallbacks(timeLoop);handler.removeCallbacks(mediaLoop);handler.removeCallbacks(solarReadLoop);handler.removeCallbacks(solarRefreshLoop);handler.removeCallbacks(weatherLoop);handler.removeCallbacks(securityLoop);CookieManager.getInstance().flush();super.onStop();}
    @Override public void onBackPressed(){if(portalVisible){readSolar();showDashboard();}else super.onBackPressed();}
    @Override protected void onDestroy(){running=false;handler.removeCallbacksAndMessages(null);pool.shutdownNow();securityPool.shutdownNow();portal.destroy();super.onDestroy();}
}
