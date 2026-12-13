package com.xkrellix.zip2apk;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ContentValues;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.view.Gravity;
import android.widget.*;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_ZIP = 41;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText ownerInput, repoInput, tokenInput;
    private TextView fileLabel, status;
    private Button buildButton, installButton;
    private ProgressBar progress;
    private File builtApk;
    private Uri selectedZip;
    private String selectedName = "";
    private LinearLayout root;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // Edge-to-edge: фон приложения рисуется под системными панелями.
        android.view.Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        View decor = window.getDecorView();
        decor.setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarDividerColor(Color.TRANSPARENT);
        }
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private GradientDrawableBg bg(int color, int radius) { return new GradientDrawableBg(color, dp(radius)); }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(Color.rgb(12,15,27));
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(22), dp(18), dp(22), dp(18));
        root.setBackgroundColor(Color.rgb(12,15,27));
        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("ZIP2APK", 29, Color.WHITE, true);
        root.addView(brand);
        TextView subtitle = text("Превращай ZIP в Android-приложение", 13, 0xff9aa7c2, false);
        LinearLayout.LayoutParams subParams = matchWrap();
        subParams.bottomMargin = dp(20);
        root.addView(subtitle, subParams);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(15), dp(15), dp(15));
        panel.setBackground(bg(0xff1a2235, 18));
        root.addView(panel, matchWrap());

        TextView githubTitle = text("GITHUB", 11, 0xff9aa7c2, true);
        githubTitle.setLetterSpacing(0.08f);
        panel.addView(githubTitle);

        LinearLayout accountRow = new LinearLayout(this);
        accountRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = matchWrap();
        rowParams.topMargin = dp(8);
        panel.addView(accountRow, rowParams);

        ownerInput = field("Пользователь");
        repoInput = field("Репозиторий");
        android.content.SharedPreferences prefs = getSharedPreferences("settings",0);
        ownerInput.setText(prefs.getString("owner","xkrellix333"));
        repoInput.setText(prefs.getString("repo","zip2apk"));
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(50), 1f);
        accountRow.addView(ownerInput, half);
        View spacer = new View(this);
        accountRow.addView(spacer, new LinearLayout.LayoutParams(dp(8), 1));
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(50), 1f);
        repoInput.setLayoutParams(half2);
        accountRow.addView(repoInput, half2);

        tokenInput = field("Токен доступа GitHub");
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setText(TokenVault.load(this));
        tokenInput.setSaveEnabled(false);
        LinearLayout.LayoutParams tokenParams = matchWrap();
        tokenParams.topMargin = dp(8);
        panel.addView(tokenInput, tokenParams);
        tokenInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                try { TokenVault.save(MainActivity.this, s.toString()); }
                catch (Exception ignored) {
                    if (status != null) status.setText("Не удалось сохранить токен.");
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        TextView fileTitle = text("АРХИВ ПРОЕКТА", 11, 0xff9aa7c2, true);
        fileTitle.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams fileTitleParams = matchWrap();
        fileTitleParams.topMargin = dp(17);
        root.addView(fileTitle, fileTitleParams);

        Button choose = button("＋  Выбрать ZIP-файл");
        choose.setBackground(bg(0xff29334d, 14));
        LinearLayout.LayoutParams chooseParams = matchWrap();
        chooseParams.topMargin = dp(8);
        root.addView(choose, chooseParams);
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("application/zip");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, PICK_ZIP);
        });

        fileLabel = text("Файл ещё не выбран", 12, 0xffaab6cc, false);
        fileLabel.setGravity(Gravity.CENTER);
        fileLabel.setPadding(dp(8), dp(9), dp(8), dp(9));
        root.addView(fileLabel, matchWrap());

        buildButton = button("СОБРАТЬ APK  →");
        buildButton.setTextSize(15);
        buildButton.setMinHeight(dp(54));
        LinearLayout.LayoutParams buildParams = matchWrap();
        buildParams.topMargin = dp(4);
        root.addView(buildButton, buildParams);
        buildButton.setOnClickListener(v -> startBuild());

        LinearLayout statusPanel = new LinearLayout(this);
        statusPanel.setOrientation(LinearLayout.VERTICAL);
        statusPanel.setPadding(dp(13), dp(11), dp(13), dp(11));
        statusPanel.setBackground(bg(0xff151d2e, 14));
        LinearLayout.LayoutParams statusPanelParams = matchWrap();
        statusPanelParams.topMargin = dp(13);
        root.addView(statusPanel, statusPanelParams);
        TextView statusTitle = text("СТАТУС", 10, 0xff8998b5, true);
        statusTitle.setLetterSpacing(0.08f);
        statusPanel.addView(statusTitle);
        status = text("Выберите ZIP-архив, чтобы начать.", 12, 0xffd5def0, false);
        status.setPadding(0, dp(4), 0, 0);
        statusPanel.addView(status);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = matchWrap();
        progressParams.topMargin = dp(10);
        statusPanel.addView(progress, progressParams);

        installButton = button("УСТАНОВИТЬ APK  ↓");
        installButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams installParams = matchWrap();
        installParams.topMargin = dp(10);
        root.addView(installButton, installParams);
        installButton.setOnClickListener(v -> installBuiltApk());

        TextView note = text("Android Gradle и HTML  ·  до 45 МБ", 10, 0xff71809b, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(11);
        root.addView(note, noteParams);
    }

    private LinearLayout.LayoutParams matchWrap(){ return new LinearLayout.LayoutParams(-1,-2); }
    private TextView text(String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t; }
    private EditText field(String hint){ EditText e=new EditText(this); e.setSingleLine(true); e.setTextSize(14); e.setTextColor(Color.WHITE); e.setHintTextColor(0xff71809b); e.setHint(hint); e.setPadding(dp(12),dp(8),dp(12),dp(8)); e.setBackground(bg(0xff111827,10)); LinearLayout.LayoutParams p=matchWrap(); p.topMargin=dp(10); e.setLayoutParams(p); return e; }
    private Button button(String label){
        Button b=new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackground(bg(0xff6558e8,14));
        b.setPadding(dp(12),dp(12),dp(12),dp(12));
        b.setSoundEffectsEnabled(true);
        b.setOnTouchListener((view,event) -> {
            if(event.getAction()==android.view.MotionEvent.ACTION_DOWN){
                view.animate().cancel();
                view.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.86f).setDuration(90).start();
            } else if(event.getAction()==android.view.MotionEvent.ACTION_UP ||
                      event.getAction()==android.view.MotionEvent.ACTION_CANCEL){
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.3f)).start();
            }
            return false;
        });
        return b;
    }
    private static class GradientDrawableBg extends android.graphics.drawable.GradientDrawable { GradientDrawableBg(int color,int radius){setColor(color);setCornerRadius(radius);} }

    @Override protected void onActivityResult(int req,int result,Intent data){ super.onActivityResult(req,result,data); if(req==PICK_ZIP && result==RESULT_OK && data!=null){ selectedZip=data.getData(); getContentResolver().takePersistableUriPermission(selectedZip,data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)); selectedName=selectedZip.getLastPathSegment(); if(selectedName==null)selectedName="selected.zip"; fileLabel.setText("Выбран файл: " + selectedName); } }

    private void startBuild(){
        if(selectedZip==null){ status.setText("Сначала выберите ZIP-архив."); return; }
        String owner=ownerInput.getText().toString().trim(), repo=repoInput.getText().toString().trim(), token=tokenInput.getText().toString().trim();
        if(owner.isEmpty()||repo.isEmpty()||token.isEmpty()){ status.setText("Заполните пользователя GitHub, репозиторий и токен."); return; }
        getSharedPreferences("settings",0).edit().putString("owner",owner).putString("repo",repo).apply();
        builtApk=null;
        installButton.setVisibility(View.GONE);
        buildButton.setEnabled(false);
        buildButton.setText("СБОРКА ЗАПУЩЕНА…");
        setProgress("Подготавливаем ZIP-архив…", true);
        executor.execute(() -> {
            try {
                byte[] zip=readSelectedZip();
                validateZip(zip);
                runBuild(owner,repo,token,zip);
            } catch(Exception ex) {
                showProgressError("Не удалось получить APK: " + safeMessage(ex));
            } finally {
                runOnUiThread(() -> {
                    buildButton.setEnabled(true);
                    buildButton.setText("СОБРАТЬ APK  →");
                });
            }
        });
    }

    private byte[] readSelectedZip() throws Exception {
        try(InputStream in=getContentResolver().openInputStream(selectedZip); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null)throw new Exception("Не удалось открыть архив.");
            byte[] b=new byte[8192]; int n;
            while((n=in.read(b))!=-1){out.write(b,0,n); if(out.size()>45*1024*1024)throw new Exception("ZIP больше 45 МБ. Выберите архив меньшего размера.");}
            return out.toByteArray();
        }
    }

    private void validateZip(byte[] data) throws Exception {
        boolean valid=false;
        try(ZipInputStream zin=new ZipInputStream(new ByteArrayInputStream(data))){
            ZipEntry e; int count=0;
            while((e=zin.getNextEntry())!=null){
                count++;
                if(count>20000)throw new Exception("В архиве слишком много файлов.");
                String n=e.getName().replace('\\','/');
                if(n.startsWith("/")||n.contains("../"))throw new Exception("В ZIP обнаружен небезопасный путь.");
                if(!e.isDirectory()&&(n.endsWith("settings.gradle")||n.endsWith("settings.gradle.kts")||n.endsWith("build.gradle")||n.endsWith("index.html")))valid=true;
            }
        }
        if(!valid)throw new Exception("В ZIP не найден Android-проект Gradle или файл index.html.");
    }

    private void runBuild(String owner,String repo,String token,byte[] zip) throws Exception {
        String apiRoot="https://api.github.com/repos/"+owner+"/"+repo;
        setProgress("Загружаем ZIP в репозиторий…", true);
        JSONObject body=new JSONObject();
        body.put("message","ZIP2APK: upload build input");
        body.put("content",Base64.getEncoder().encodeToString(zip));
        body.put("branch","main");
        String existingSha=findFileSha(owner,repo,token,"input.zip");
        if(existingSha!=null)body.put("sha",existingSha);
        request("PUT",apiRoot+"/contents/input.zip",token,body.toString());

        long previousRunId=latestWorkflowRunId(apiRoot,token);
        String dispatchTime=java.time.Instant.now().toString();
        setProgress("Запускаем облачную сборку…", true);
        JSONObject dispatch=new JSONObject();
        dispatch.put("ref","main");
        request("POST",apiRoot+"/actions/workflows/build.yml/dispatches",token,dispatch.toString());

        long runId=waitForNewRun(apiRoot,token,dispatchTime,previousRunId);
        setProgress("Сборка APK выполняется… Ожидаем GitHub Actions.", true);
        waitForRunCompletion(apiRoot,token,runId);

        setProgress("Сборка готова. Получаем артефакт…", true);
        JSONObject artifact=waitForArtifact(apiRoot,token,runId);
        File artifactZip=downloadArtifact(apiRoot,token,artifact.getLong("id"));
        setProgress("Извлекаем и проверяем APK…", true);
        File apk=extractApk(artifactZip);
        saveToDownloads(apk);
        builtApk=apk;
        showBuildSuccess(apk);
    }

    private long latestWorkflowRunId(String apiRoot,String token) throws Exception {
        JSONObject data=new JSONObject(request("GET",apiRoot+"/actions/workflows/build.yml/runs?branch=main&event=workflow_dispatch&per_page=1",token,null));
        JSONArray runs=data.optJSONArray("workflow_runs");
        return runs==null||runs.length()==0 ? 0L : runs.getJSONObject(0).optLong("id",0L);
    }

    private long waitForNewRun(String apiRoot,String token,String dispatchTime,long previousRunId) throws Exception {
        String url=apiRoot+"/actions/workflows/build.yml/runs?branch=main&event=workflow_dispatch&per_page=10";
        for(int i=0;i<36;i++){
            JSONObject data=new JSONObject(request("GET",url,token,null));
            JSONArray runs=data.optJSONArray("workflow_runs");
            if(runs!=null){
                for(int j=0;j<runs.length();j++){
                    JSONObject run=runs.getJSONObject(j);
                    String created=run.optString("created_at","");
                    long id=run.optLong("id",0L);
                    if(id>previousRunId && !created.isEmpty() && java.time.Instant.parse(created).isAfter(java.time.Instant.parse(dispatchTime).minusSeconds(3))) return id;
                }
            }
            Thread.sleep(2500);
        }
        throw new Exception("GitHub не вернул новую сборку. Проверьте права токена Actions: Read.");
    }

    private void waitForRunCompletion(String apiRoot,String token,long runId) throws Exception {
        String url=apiRoot+"/actions/runs/"+runId;
        for(int i=0;i<450;i++){
            JSONObject run=new JSONObject(request("GET",url,token,null));
            if("completed".equals(run.optString("status",""))){
                String conclusion=run.optString("conclusion","");
                if(!"success".equals(conclusion)){
                    String details=run.optString("html_url","");
                    throw new Exception("GitHub завершил сборку со статусом: "+conclusion+". Журнал: "+details);
                }
                return;
            }
            Thread.sleep(5000);
        }
        throw new Exception("Сборка длится слишком долго. Проверьте GitHub Actions.");
    }

    private JSONObject waitForArtifact(String apiRoot,String token,long runId) throws Exception {
        String url=apiRoot+"/actions/runs/"+runId+"/artifacts?per_page=100";
        for(int i=0;i<8;i++){
            JSONObject data=new JSONObject(request("GET",url,token,null));
            JSONArray items=data.optJSONArray("artifacts");
            if(items!=null){
                for(int j=0;j<items.length();j++){
                    JSONObject item=items.getJSONObject(j);
                    if("ZIP2APK-output".equals(item.optString("name")) && !item.optBoolean("expired",false)) return item;
                }
            }
            Thread.sleep(2000);
        }
        throw new Exception("Сборка успешна, но артефакт ZIP2APK-output не найден.");
    }

    private File downloadArtifact(String apiRoot,String token,long artifactId) throws Exception {
        URL endpoint=new URL(apiRoot+"/actions/artifacts/"+artifactId+"/zip");
        HttpURLConnection c=(HttpURLConnection)endpoint.openConnection();
        c.setRequestMethod("GET");
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        int code=c.getResponseCode();
        String location=c.getHeaderField("Location");
        if(code==301||code==302||code==303||code==307||code==308){
            c.disconnect();
            if(location==null || !location.startsWith("https://"))throw new Exception("GitHub вернул некорректную ссылку артефакта.");
            c=(HttpURLConnection)new URL(location).openConnection();
            c.setConnectTimeout(20000);
            c.setReadTimeout(120000);
        } else if(code<200||code>=300){
            c.disconnect();
            throw new Exception("Не удалось скачать артефакт (HTTP "+code+"). Проверьте разрешение Actions: Read.");
        }
        File target=new File(getCacheDir(),"zip2apk-artifact.zip");
        try(InputStream in=c.getInputStream(); FileOutputStream out=new FileOutputStream(target)){
            byte[] buffer=new byte[16384]; int n; long total=0;
            while((n=in.read(buffer))!=-1){
                total+=n;
                if(total>200L*1024L*1024L)throw new Exception("Артефакт больше 200 МБ.");
                out.write(buffer,0,n);
            }
        } finally { c.disconnect(); }
        if(!target.isFile()||target.length()<100)throw new Exception("GitHub вернул пустой артефакт.");
        return target;
    }

    private File extractApk(File archive) throws Exception {
        File dir=new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"ZIP2APK");
        if(!dir.exists()&&!dir.mkdirs())throw new Exception("Не удалось создать папку для APK.");
        File apk=new File(dir,"ZIP2APK-app-debug.apk");
        boolean found=false;
        try(ZipInputStream in=new ZipInputStream(new FileInputStream(archive))){
            ZipEntry entry;
            while((entry=in.getNextEntry())!=null){
                if(!entry.isDirectory() && entry.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".apk")){
                    try(FileOutputStream out=new FileOutputStream(apk)){
                        byte[] b=new byte[16384]; int n; long size=0;
                        while((n=in.read(b))!=-1){size+=n;if(size>180L*1024L*1024L)throw new Exception("APK больше 180 МБ.");out.write(b,0,n);}
                    }
                    found=true;
                    break;
                }
            }
        }
        if(!found||!apk.isFile()||apk.length()<10240)throw new Exception("В артефакте не найден корректный APK.");
        try(ZipFile check=new ZipFile(apk)){
            if(check.getEntry("AndroidManifest.xml")==null)throw new Exception("Файл из артефакта не похож на Android APK.");
        }
        return apk;
    }

    private void saveToDownloads(File apk) throws Exception {
        if(android.os.Build.VERSION.SDK_INT>=29){
            ContentValues values=new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME,"ZIP2APK-app-debug.apk");
            values.put(MediaStore.Downloads.MIME_TYPE,"application/vnd.android.package-archive");
            values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ZIP2APK");
            values.put(MediaStore.Downloads.IS_PENDING,1);
            Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new Exception("APK собран, но не удалось сохранить его в Download.");
            try(InputStream in=new FileInputStream(apk); OutputStream out=getContentResolver().openOutputStream(uri)){
                if(out==null)throw new Exception("Не удалось записать APK в Download.");
                byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            } catch(Exception e){
                getContentResolver().delete(uri,null,null);
                throw e;
            }
            ContentValues done=new ContentValues();done.put(MediaStore.Downloads.IS_PENDING,0);
            getContentResolver().update(uri,done,null,null);
        }
    }

    private void showBuildSuccess(File apk){
        runOnUiThread(()->{
            progress.setIndeterminate(false);
            progress.setProgress(100);
            status.setText("APK готов! Сохранён в Download/ZIP2APK. Размер: "+android.text.format.Formatter.formatShortFileSize(this,apk.length()));
            installButton.setVisibility(View.VISIBLE);
        });
    }

    private void installBuiltApk(){
        if(builtApk==null||!builtApk.exists()){status.setText("APK не найден. Запустите сборку ещё раз.");return;}
        if(android.os.Build.VERSION.SDK_INT>=26 && !getPackageManager().canRequestPackageInstalls()){
            status.setText("Разрешите установку приложений из ZIP2APK, затем нажмите «УСТАНОВИТЬ APK» ещё раз.");
            Intent settings=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()));
            startActivity(settings);
            return;
        }
        try{
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".fileprovider",builtApk);
            Intent intent=new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri,"application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        }catch(Exception e){status.setText("Не удалось открыть установщик: "+safeMessage(e));}
    }

    private void setProgress(String message,boolean indeterminate){
        runOnUiThread(()->{
            status.setText(message);
            progress.setVisibility(View.VISIBLE);
            progress.setIndeterminate(indeterminate);
            if(!indeterminate)progress.setProgress(0);
        });
    }

    private void showProgressError(String message){
        runOnUiThread(()->{
            status.setText(message);
            progress.setVisibility(View.VISIBLE);
            progress.setIndeterminate(false);
            progress.setProgress(0);
        });
    }

    private String findFileSha(String owner,String repo,String token,String filePath) {
        try {
            JSONObject ref = new JSONObject(request("GET","https://api.github.com/repos/"+owner+"/"+repo+"/git/ref/heads/main",token,null));
            String commitSha = ref.getJSONObject("object").getString("sha");
            JSONObject commit = new JSONObject(request("GET","https://api.github.com/repos/"+owner+"/"+repo+"/git/commits/"+commitSha,token,null));
            String treeSha = commit.getJSONObject("tree").getString("sha");
            JSONObject tree = new JSONObject(request("GET","https://api.github.com/repos/"+owner+"/"+repo+"/git/trees/"+treeSha+"?recursive=1",token,null));
            JSONArray entries = tree.getJSONArray("tree");
            for(int i=0;i<entries.length();i++){ JSONObject entry=entries.getJSONObject(i); if(filePath.equals(entry.optString("path"))) return entry.optString("sha",null); }
        } catch(Exception ignored) { }
        return null;
    }
    private String request(String method,String address,String token,String payload) throws Exception { HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection(); c.setRequestMethod(method); c.setConnectTimeout(20000); c.setReadTimeout(30000); c.setRequestProperty("Accept","application/vnd.github+json"); c.setRequestProperty("Authorization","Bearer "+token); c.setRequestProperty("X-GitHub-Api-Version","2022-11-28"); if(payload!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream o=c.getOutputStream()){o.write(payload.getBytes(StandardCharsets.UTF_8));}} int code=c.getResponseCode(); InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream(); ByteArrayOutputStream out=new ByteArrayOutputStream(); if(stream!=null){byte[]b=new byte[4096];int n;while((n=stream.read(b))!=-1)out.write(b,0,n);} String response=out.toString("UTF-8"); c.disconnect(); if(code<200||code>=300)throw new Exception("GitHub API "+code+": "+response.substring(0,Math.min(260,response.length()))); return response; }
    private void showStatus(String s){runOnUiThread(()->status.setText(s));}
    private String safeMessage(Exception e){String m=e.getMessage();return m==null?"Unknown error":m;}
    @Override protected void onDestroy(){super.onDestroy();executor.shutdown();}
}
