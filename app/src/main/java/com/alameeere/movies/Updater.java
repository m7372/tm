package com.alameeere.movies;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

/** التحديث من داخل التطبيق عبر إصدارات GitHub للمستودع m7372/tm */
public final class Updater {
    static final String API="https://api.github.com/repos/m7372/tm/releases/latest";
    static final String ACTION="com.alameeere.movies.INSTALL_STATUS";
    private final Activity a;private String pendingUrl;private long pendingSize;
    Updater(Activity a){this.a=a;}

    @SuppressWarnings("deprecation")
    long versionCode(){try{PackageInfo p=a.getPackageManager().getPackageInfo(a.getPackageName(),0);return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}catch(Exception e){return 0;}}
    String versionName(){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){return "?";}}
    private static String mb(long b){return b<=0?"?":String.format(Locale.US,"%.1f MB",b/1048576f);}
    private void toast(String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}

    void check(boolean silent){
        if(silent){long last=Store.prefs().getLong("upd_last",0);if(System.currentTimeMillis()-last<3*3600_000L)return;}
        if(!silent)Toast.makeText(a,"جارٍ التحقق من وجود تحديث…",Toast.LENGTH_SHORT).show();
        App.pool.execute(()->{
            try{
                Request rq=new Request.Builder().url(API).header("Accept","application/vnd.github+json").header("User-Agent","AlameeereMovies").build();
                JSONObject j;
                try(Response r=Net.client.newCall(rq).execute()){
                    if(r.code()==404)throw new Exception("لا يوجد إصدار منشور بعد");
                    if(!r.isSuccessful())throw new Exception("HTTP "+r.code());
                    j=new JSONObject(r.body().string());
                }
                Store.prefs().edit().putLong("upd_last",System.currentTimeMillis()).apply();
                long remote=0;try{remote=Long.parseLong(j.optString("tag_name","").replaceAll("[^0-9]",""));}catch(Exception ignored){}
                String apk=null;long size=0;JSONArray as=j.optJSONArray("assets");
                if(as!=null)for(int i=0;i<as.length();i++){JSONObject x=as.getJSONObject(i);if(x.optString("name").endsWith(".apk")){apk=x.optString("browser_download_url");size=x.optLong("size");break;}}
                final long rv=remote;final String url=apk;final long sz=size;final String notes=j.optString("body","").trim();final String nm=j.optString("name","");
                App.ui.post(()->{
                    if(a.isFinishing())return;
                    if(rv>versionCode()&&url!=null){
                        new AlertDialog.Builder(a).setTitle("تحديث جديد متاح").setMessage("الإصدار الحالي: "+versionName()+"\nالإصدار الجديد: "+nm+"\nالحجم: "+mb(sz)+(notes.isEmpty()?"":"\n\n"+notes))
                            .setNegativeButton("لاحقًا",null).setPositiveButton("تحديث الآن",(d,w)->download(url,sz)).show();
                    }else if(!silent)new AlertDialog.Builder(a).setTitle("لا يوجد تحديث").setMessage("أنت تستخدم أحدث إصدار ("+versionName()+").").setPositiveButton("تمام",null).show();
                });
            }catch(Exception e){if(!silent)App.ui.post(()->toast("تعذر التحقق من التحديث: "+e.getMessage()));}
        });
    }

    private void download(String url,long size){
        if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
            pendingUrl=url;pendingSize=size;
            new AlertDialog.Builder(a).setTitle("إذن تثبيت التحديثات").setMessage("فعّل «السماح من هذا المصدر» لتطبيق Alameeere Movies، ثم ارجع وسيكمل التحديث تلقائيًا.")
                .setPositiveButton("فتح الإعداد",(d,w)->{try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception e){toast("افتح الإعدادات يدويًا");}})
                .setNegativeButton("إلغاء",(d,w)->pendingUrl=null).show();
            return;
        }
        if(Build.VERSION.SDK_INT<26&&!unknownSourcesOn()){
            pendingUrl=url;pendingSize=size;
            new AlertDialog.Builder(a).setTitle("إذن تثبيت التحديثات").setMessage("فعّل «مصادر غير معروفة» من إعدادات الأمان، ثم ارجع وسيكمل التحديث تلقائيًا.")
                .setPositiveButton("فتح الإعداد",(d,w)->{try{a.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));}catch(Exception e){toast("افتح الإعدادات ← الأمان ← مصادر غير معروفة");}})
                .setNegativeButton("إلغاء",(d,w)->pendingUrl=null).show();
            return;
        }
        ProgressBar pb=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(100);
        int p=Ui.dp(a,24);pb.setPadding(p,p,p,p/2);
        TextView tv=new TextView(a);tv.setPadding(p,0,p,p);
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);box.addView(pb);box.addView(tv);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle("جارٍ تنزيل التحديث…").setView(box).setCancelable(false).show();
        App.pool.execute(()->{
            PackageInstaller.Session session=null;
            try(Response r=Net.client.newCall(new Request.Builder().url(url).header("User-Agent","AlameeereMovies").build()).execute()){
                if(!r.isSuccessful())throw new Exception("HTTP "+r.code());
                long total=r.body().contentLength();if(total<=0)total=size;
                PackageInstaller pi=a.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams sp=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                sp.setAppPackageName(a.getPackageName());if(total>0)sp.setSize(total);
                int id=pi.createSession(sp);session=pi.openSession(id);
                final long t=total;
                try(InputStream in=r.body().byteStream();OutputStream out=session.openWrite("update.apk",0,total>0?total:-1)){
                    byte[] b=new byte[65536];int n;long done=0;int last=-1;
                    while((n=in.read(b))>0){out.write(b,0,n);done+=n;if(t>0){int pc=(int)(done*100/t);if(pc!=last){last=pc;final long dn=done;App.ui.post(()->{pb.setProgress(pc);tv.setText(mb(dn)+" / "+mb(t));});}}}
                    session.fsync(out);
                }
                Intent i=new Intent(a,MainActivity.class).setAction(ACTION).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
                session.commit(PendingIntent.getActivity(a,id,i,flags).getIntentSender());session.close();session=null;
                App.ui.post(dlg::dismiss);
            }catch(Exception e){if(session!=null)try{session.abandon();}catch(Exception ignored){}App.ui.post(()->{dlg.dismiss();toast("فشل التحديث: "+e.getMessage());});}
        });
    }

    @SuppressWarnings("deprecation")
    private boolean unknownSourcesOn(){
        try{return Settings.Secure.getInt(a.getContentResolver(),Settings.Secure.INSTALL_NON_MARKET_APPS,0)==1;}catch(Exception e){return true;}
    }
    /** يُستدعى عند الرجوع من إعداد السماح بالتثبيت */
    void onResume(){
        if(pendingUrl!=null&&(Build.VERSION.SDK_INT<26?unknownSourcesOn():a.getPackageManager().canRequestPackageInstalls())){String u=pendingUrl;pendingUrl=null;download(u,pendingSize);}
    }

    @SuppressWarnings("deprecation")
    void handleIntent(Intent in){
        if(in==null||!ACTION.equals(in.getAction()))return;
        int st=in.getIntExtra(PackageInstaller.EXTRA_STATUS,-999);
        if(st==PackageInstaller.STATUS_PENDING_USER_ACTION){Intent c=in.getParcelableExtra(Intent.EXTRA_INTENT);if(c!=null){c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);try{a.startActivity(c);}catch(Exception e){toast("تعذر فتح شاشة التثبيت");}}}
        else if(st==PackageInstaller.STATUS_SUCCESS)toast("تم التحديث بنجاح");
        else if(st!=-999){String m=in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            new AlertDialog.Builder(a).setTitle("لم يكتمل التحديث").setMessage((st==PackageInstaller.STATUS_FAILURE_CONFLICT||st==PackageInstaller.STATUS_FAILURE_INCOMPATIBLE?"توقيع النسخة المثبتة مختلف. احذف التطبيق مرة واحدة وثبّت آخر نسخة.\n\n":"")+(m==null?"":m)).setPositiveButton("تمام",null).show();}
    }
}
