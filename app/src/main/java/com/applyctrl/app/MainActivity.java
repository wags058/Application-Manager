package com.applyctrl.app;

import android.app.Activity;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.io.FileOutputStream;
import java.io.File;
import android.widget.CheckBox;
import android.provider.Settings;
import android.content.pm.Signature;
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.content.ClipData;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int INK = Color.rgb(19, 43, 45);
    private static final int MUTED = Color.rgb(82, 107, 103);
    private static final int TEAL = Color.rgb(20, 97, 92);
    private static final int DARK = Color.rgb(18, 59, 60);
    private static final int BACKGROUND = Color.rgb(242, 245, 243);
    private static final int LINE = Color.rgb(217, 228, 224);
    private static final int WHITE = Color.WHITE;
    private static final int FLAG_BACKGROUND = Color.rgb(255, 241, 241);
    private static final int FLAG_BORDER = Color.rgb(229, 190, 190);
    private static final int FLAG_INK = Color.rgb(158, 56, 56);
    private static final int DATA_PICKER = 200;
    private static final int APK_PICKER = 201;
    private static final int INSTALL_SETTINGS = 202;
    private static final long MAX_APK_BYTES = 64L * 1024 * 1024;
    private static final String APK_MIME = "application/vnd.android.package-archive";
    private static final String APK_URI_PREF = "apk-update-uri";
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private JSONObject data;
    private SharedPreferences prefs;
    private LinearLayout shell, body;
    private TextView updateButton;
    private ScrollView scroll;
    private String section = "home";
    private boolean importing = false;
    private final Set<String> flaggedJobs = new HashSet<>();
    private final Set<String> expandedJobs = new HashSet<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("job-search", MODE_PRIVATE);
        flaggedJobs.addAll(prefs.getStringSet("flagged-job-ids", new HashSet<>()));
        if (state != null) {
            ArrayList<String> expanded = state.getStringArrayList("expanded-jobs");
            if (expanded != null) expandedJobs.addAll(expanded);
        }
        getWindow().setStatusBarColor(DARK);
        getWindow().setNavigationBarColor(BACKGROUND);
        try {
            String cached = prefs.getString("data", null);
            if (cached != null) data = validate(new JSONObject(cached));
        } catch (Exception ignored) { }
        if (data == null) {
            try (InputStream input = getAssets().open("job-search-data.json")) {
                data = validate(new JSONObject(read(input)));
            } catch (Exception error) {
                new AlertDialog.Builder(this).setTitle("Could not load job data")
                        .setMessage(error.getMessage()).setPositiveButton("OK", null).show();
            }
        }
        if (state != null) section = state.getString("section", "home");
        render();
        if(state==null&&prefs.contains(FLAGS_URI))syncKnownFlags(false);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("section", section);
        state.putStringArrayList("expanded-jobs", new ArrayList<>(expandedJobs));
        super.onSaveInstanceState(state);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private LinearLayout horizontal() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }
    private GradientDrawable rounded(int color, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setIncludeFontPadding(true);
        return view;
    }
    private TextView tap(String label, boolean filled, Runnable action) {
        TextView view = text(label, 15, filled ? WHITE : TEAL, true);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(48));
        view.setPadding(dp(14), dp(11), dp(14), dp(11));
        view.setBackground(rounded(filled ? TEAL : WHITE, filled ? TEAL : LINE, 11));
        view.setFocusable(true);
        view.setClickable(true);
        view.setOnClickListener(v -> action.run());
        return view;
    }
    private void add(LinearLayout parent, View child, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(bottom);
        parent.addView(child, lp);
    }
    private void spacer(LinearLayout parent, int h) { add(parent, new View(this), h); }
    private void render() {
        shell = vertical();
        shell.setBackgroundColor(DARK);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            shell.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        } else {
            shell.setFitsSystemWindows(true);
        }

        LinearLayout toolbar = horizontal();
        toolbar.setPadding(dp(16), dp(11), dp(16), dp(11));
        toolbar.setBackgroundColor(DARK);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        toolbar.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView brand = text("Application Manager", 17, WHITE, true);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(0, -2, 1);
        brandLp.leftMargin = dp(10);
        toolbar.addView(brand, brandLp);
        updateButton = text(importing ? "Updating…" : "Update", 15, WHITE, true);
        updateButton.setContentDescription("Update job data from the linked file");
        updateButton.setPadding(dp(10), dp(12), 0, dp(12));
        updateButton.setEnabled(!importing);
        updateButton.setOnClickListener(v -> updateFromSource());
        updateButton.setOnLongClickListener(v->{connectFlags();return true;});
        toolbar.addView(updateButton);
        shell.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);
        body = vertical();
        body.setPadding(dp(18), dp(23), dp(18), dp(24));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(shell);
        shell.requestApplyInsets();
        if (section.equals("home")) renderHome();
        else if (section.equals("resumes") || section.equals("coverLetters")) renderDocuments();
        else renderJobs();
    }
    private void navigate(String destination) {
        section = destination;
        render();
    }
    @Override public void onBackPressed() {
        if (!section.equals("home")) navigate("home");
        else super.onBackPressed();
    }
    private int count(String category, String array) {
        int result = 0;
        if (data == null) return result;
        JSONArray items = data.optJSONArray(array);
        for (int i = 0; i < items.length(); i++)
            if (category.equals(items.optJSONObject(i).optString("category"))) result++;
        return result;
    }
    private void renderHome() {
        TextView title = text("Your job search",32,INK,true);
        add(body,title,3);
        add(body,text("Your documents and opportunities",16,MUTED,false),22);
        tile("Resumes","Open your resume documents","▤",count("resumes","documents"),"resumes",0xffe4f1ed,TEAL);
        tile("Cover Letters","Letters for different positions","✉",count("coverLetters","documents"),"coverLetters",0xfff4e9d7,0xff97601d);
        tile("Jobs Applied For","Review submitted applications","✓",count("applied","jobs"),"applied",0xffe1eaf5,0xff315d97);
        tile("Potential Jobs","Saved roles and application links","⌕",count("potential","jobs"),"potential",0xffe9e9f5,0xff69548e);
        spacer(body,6);
        String updatedAt = data == null ? "" : data.optString("updatedAt");
        add(body,text(updatedAt.isEmpty() ? "No data imported yet" : "Job data updated " + updatedAt,14,MUTED,false),12);
        add(body,text("App version " + installedVersionName(),14,MUTED,false),12);
        add(body,tap("Choose data source",false,()->connectSource()),0);
        add(body,tap("Choose app update source",false,()->chooseApk()),0);
        add(body,tap("Connect shared flags",false,()->connectFlags()),0);
    }
    private void tile(String title, String description, String symbol, int count, String target, int iconColor, int iconInk) {
        LinearLayout card = horizontal();card.setBackground(rounded(WHITE,LINE,17));card.setPadding(dp(15),dp(17),dp(15),dp(17));
        TextView icon = text(symbol,26,iconInk,true);icon.setGravity(Gravity.CENTER);icon.setBackground(rounded(iconColor,0,13));
        card.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout labels=vertical();add(labels,text(title,20,INK,true),1);add(labels,text(description,13,MUTED,false),0);
        LinearLayout.LayoutParams labelLp=new LinearLayout.LayoutParams(0,-2,1);labelLp.leftMargin=dp(12);labelLp.rightMargin=dp(6);card.addView(labels,labelLp);
        card.addView(text(Integer.toString(count),24,DARK,true));
        card.setFocusable(true);card.setClickable(true);card.setOnClickListener(v->navigate(target));
        add(body,card,12);
    }
    private void pageHeading(String title) {
        TextView home=tap("‹ Home",false,()->navigate("home"));
        LinearLayout.LayoutParams backLp=new LinearLayout.LayoutParams(-2,-2);backLp.bottomMargin=dp(14);body.addView(home,backLp);
        add(body,text(title,29,INK,true),18);
    }
    private LinearLayout card() {
        LinearLayout card=vertical();card.setBackground(rounded(WHITE,LINE,15));card.setPadding(dp(16),dp(16),dp(16),dp(16));return card;
    }
    private void renderDocuments() {
        boolean resumes=section.equals("resumes");
        pageHeading(resumes?"Resumes":"Cover Letters");
        if(data==null) return;
        JSONObject folders=data.optJSONObject("folders");
        String folder=folders==null?"":folders.optString(section);
        JSONArray docs=data.optJSONArray("documents");
        for(int i=0;i<docs.length();i++) {
            JSONObject doc=docs.optJSONObject(i);
            if(!section.equals(doc.optString("category")))continue;
            LinearLayout row=horizontal();
            row.setBackground(rounded(WHITE,LINE,15));
            row.setPadding(dp(14),dp(17),dp(14),dp(17));
            TextView icon=text("▤",24,TEAL,true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(rounded(0xffe4f1ed,0,12));
            row.addView(icon,new LinearLayout.LayoutParams(dp(44),dp(44)));
            LinearLayout labels=vertical();
            add(labels,text(doc.optString("title"),18,INK,true),3);
            add(labels,text(doc.optString("format","Document"),14,MUTED,false),0);
            String notes=doc.optString("notes");
            if(!notes.isEmpty())add(labels,text(notes,13,MUTED,false),0);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.leftMargin=dp(12);lp.rightMargin=dp(8);
            row.addView(labels,lp);
            row.addView(text("›",24,TEAL,true));
            row.setFocusable(true);
            row.setClickable(true);
            row.setContentDescription("Open "+doc.optString("title"));
            row.setOnClickListener(v->openDocument(doc.optString("url")));
            add(body,row,12);
        }
        if(count(section,"documents")==0)add(body,text("No documents listed yet.",16,MUTED,false),12);
        if(isSafeUrl(folder))
            add(body,tap("Browse all "+(resumes?"resumes":"cover letters"),false,()->openLink(folder)),0);
    }
    private void renderJobs() {
        pageHeading(section.equals("applied")?"Jobs Applied For":"Potential Jobs");
        EditText search=new EditText(this);
        search.setSingleLine(true);search.setHint("Search company or position");search.setTextSize(16);search.setTextColor(INK);
        search.setPadding(dp(14),dp(10),dp(14),dp(10));search.setBackground(rounded(WHITE,LINE,11));search.setMinHeight(dp(48));
        add(body,search,14);
        LinearLayout list=vertical();add(body,list,0);body.setFocusableInTouchMode(true);body.requestFocus();
        drawJobs(list,"");
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {drawJobs(list,s.toString());}
            @Override public void afterTextChanged(Editable e) {}
        });
    }
    private void drawJobs(LinearLayout list,String query) {
        list.removeAllViews();
        if (data == null) return;

        String needle = query.trim().toLowerCase(Locale.ROOT);
        boolean potential = section.equals("potential");
        JSONArray jobs = data.optJSONArray("jobs");
        List<JSONObject> matches = new ArrayList<>();
        for (int i = 0; i < jobs.length(); i++) {
            JSONObject job = jobs.optJSONObject(i);
            if (!section.equals(job.optString("category"))) continue;
            String haystack = (job.optString("company") + " " + job.optString("title")
                    + " " + job.optString("status") + " " + job.optString("summary"))
                    .toLowerCase(Locale.ROOT);
            if (haystack.contains(needle)) matches.add(job);
        }

        // List.sort is stable: flagged jobs rise above unflagged jobs while
        // retaining the source order within each group.
        if (potential) {
            matches.sort((a, b) -> Boolean.compare(
                    flaggedJobs.contains(b.optString("id")),
                    flaggedJobs.contains(a.optString("id"))));
        }
        for (JSONObject job : matches) {
            add(list, jobCard(job, () -> {
                int offset = scroll.getScrollY();
                drawJobs(list, query);
                scroll.post(() -> scroll.scrollTo(0, offset));
            }), 12);
        }
        if (matches.isEmpty()) add(list, text("No matching jobs.", 16, MUTED, false), 0);
    }

    private LinearLayout jobCard(JSONObject job, Runnable onFlagChange) {
        String id = job.optString("id");
        boolean potential = section.equals("potential");
        boolean flagged = potential && flaggedJobs.contains(id);
        LinearLayout card = card();
        if (flagged) card.setBackground(rounded(FLAG_BACKGROUND, FLAG_BORDER, 15));

        LinearLayout heading = horizontal();
        TextView company = text(job.optString("company"), 14, TEAL, true);
        heading.addView(company, new LinearLayout.LayoutParams(0, -2, 1));
        if (potential) {
            CheckBox flag = new CheckBox(this);
            flag.setText(flagged ? "Flagged" : "Flag");
            flag.setTextSize(14);
            flag.setTextColor(flagged ? FLAG_INK : MUTED);
            flag.setMinHeight(dp(48));
            flag.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{FLAG_INK, MUTED}));
            flag.setChecked(flagged);
            flag.setContentDescription("Flag " + job.optString("title"));
            flag.setOnCheckedChangeListener((button, checked) -> {
                if (checked) flaggedJobs.add(id);
                else flaggedJobs.remove(id);
                saveFlag(id,checked);
                onFlagChange.run();
            });
            heading.addView(flag, new LinearLayout.LayoutParams(-2, -2));
        }
        add(card, heading, 2);
        add(card,text(job.optString("title"),20,INK,true),7);
        for(String field:new String[]{"location","pay","appliedDate"}) {
            String value=job.optString(field);if(!value.isEmpty())add(card,text(field.equals("appliedDate")?"Applied "+value:value,14,MUTED,false),2);
        }
        TextView status=text(job.optString("status"),14,section.equals("applied")?0xff245e40:0xff36588b,true);
        status.setPadding(dp(11),dp(5),dp(11),dp(5));status.setBackground(rounded(section.equals("applied")?0xffe7f1e8:0xffe7edf7,0,30));
        LinearLayout.LayoutParams statusLp=new LinearLayout.LayoutParams(-2,-2);statusLp.topMargin=dp(9);statusLp.bottomMargin=dp(10);card.addView(status,statusLp);
        View rule=new View(this);rule.setBackgroundColor(LINE);card.addView(rule,new LinearLayout.LayoutParams(-1,dp(1)));
        boolean expanded=expandedJobs.contains(id);
        LinearLayout detail=vertical();detail.setVisibility(expanded?View.VISIBLE:View.GONE);
        TextView disclosure=text(expanded?"Position summary    ▴":"Position summary    ▾",16,TEAL,true);disclosure.setMinHeight(dp(48));disclosure.setGravity(Gravity.CENTER_VERTICAL);
        disclosure.setFocusable(true);disclosure.setOnClickListener(v-> {
            boolean open=detail.getVisibility()!=View.VISIBLE;
            if(open) expandedJobs.add(id);
            else expandedJobs.remove(id);
            detail.setVisibility(open?View.VISIBLE:View.GONE);disclosure.setText(open?"Position summary    ▴":"Position summary    ▾");
        });
        add(card,disclosure,0);
        String[][] fields={{"Overview / fit","summary"},{"Responsibilities","responsibilities"},{"Requirements","requirements"},{"Schedule","hours"},{"Compensation","pay"},{"Deadline / timing","timing"},{"Priority","priority"},{"Referral","referral"},{"Notes","notes"},{"Listing verification","verification"}};
        for(String[] row:fields)field(detail,row[0],job.optString(row[1]));
        String url=job.optString("url");
        if(isSafeUrl(url)) {
            add(detail, text("Job posting URL", 14, TEAL, true), 1);
            TextView fullUrl = text(url, 14, INK, false);
            fullUrl.setTextIsSelectable(true);
            fullUrl.setSingleLine(false);
            fullUrl.setHorizontallyScrolling(false);
            add(detail, fullUrl, 12);
        }
        String reference=job.optString("source");if(isSafeUrl(reference)&&!reference.equals(url))add(detail,tap("Reference listing",false,()->openLink(reference)),12);
        add(card,detail,0);
        if(isSafeUrl(url))add(card,tap(job.optString("linkLabel","Open job posting"),true,()->openLink(url)),0);
        else add(card,text("Direct posting link unavailable",14,MUTED,false),0);
        return card;
    }
    private void field(LinearLayout parent,String label,String value) {
        if(value.isEmpty())return;
        if(!label.isEmpty())add(parent,text(label,14,TEAL,true),1);
        add(parent,text(value,16,INK,false),12);
    }
    private static boolean isSafeUrl(String value) {
        if(value==null||value.isEmpty())return false;
        Uri uri=Uri.parse(value);return "https".equalsIgnoreCase(uri.getScheme())&&uri.getHost()!=null;
    }
    private void openLink(String url) {
        if(!isSafeUrl(url)){toast("No valid link available.");return;}
        try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(Exception error){toast("No app is available to open this link.");}
    }
    private void openDocument(String url) {
        if(!isSafeUrl(url)){toast("No valid document link available.");return;}
        Uri uri=Uri.parse(url);
        if("docs.google.com".equalsIgnoreCase(uri.getHost())
                &&uri.getPath()!=null&&uri.getPath().startsWith("/document/")) {
            Intent docs=new Intent(Intent.ACTION_VIEW,uri);
            docs.setPackage("com.google.android.apps.docs.editors.docs");
            try {startActivity(docs);return;}
            catch(android.content.ActivityNotFoundException ignored) { }
            catch(SecurityException ignored) { }
        }
        openLink(url);
    }

    // The user's file provider grants access to the selected data source.
    // Cloud providers can expose live files, while local files remain local.
    private static boolean isDocumentUri(Uri uri) {
        return uri != null && "content".equals(uri.getScheme()) && uri.getAuthority() != null;
    }
    private boolean hasReadGrant(Uri uri) {
        for(android.content.UriPermission permission:getContentResolver().getPersistedUriPermissions()) {
            if(permission.isReadPermission()&&permission.getUri().equals(uri))return true;
        }
        return false;
    }
    private static final String FLAGS_URI="flag-file", LEDGER="flag-ledger", IDS="flagged-job-ids";
    private static final int FLAGS_PICKER=203;
    private static final Object FLAGS_LOCK=new Object(), PROVIDER_LOCK=new Object();
    private FlagLedger currentFlags(){
        return FlagLedger.load(prefs.getString(LEDGER,null),prefs.getStringSet(IDS,new HashSet<>()));
    }
    private void saveFlag(String id,boolean checked){
        synchronized(FLAGS_LOCK){
            FlagLedger ledger=currentFlags();
            ledger.set(id,checked,System.currentTimeMillis());
            prefs.edit().putString(LEDGER,ledger.pack()).putStringSet(IDS,ledger.active()).apply();
        }
        syncKnownFlags(false);
    }
    private void connectFlags(){
        new AlertDialog.Builder(this).setTitle("Sync flags with Windows")
          .setMessage("Choose Application-flags.txt in the shared job-data folder using a writable file provider. Your saved flags will merge with your Windows PC. Long-press Update to reconnect.")
          .setNegativeButton("Later",null)
          .setPositiveButton("Choose file",(dialog,which)->{
              Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                  .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|
                          Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
              try{startActivityForResult(pick,FLAGS_PICKER);}
              catch(Exception e){toast("File picker unavailable. Flags kept on this phone.");}
          }).show();
    }
    private void syncKnownFlags(boolean prompt){
        String saved=prefs.getString(FLAGS_URI,null);
        if(saved!=null)syncFlags(Uri.parse(saved),false,prompt);
        else if(prompt)connectFlags();
    }
    private String readFlags(Uri uri)throws Exception{
        try(InputStream in=getContentResolver().openInputStream(uri)){return read(in);}
    }
    private void syncFlags(Uri uri,boolean linking,boolean report){
        if(!isDocumentUri(uri)){toast("Choose Application-flags.txt from an accessible file provider.");return;}
        io.execute(()->{
            try{
                synchronized(PROVIDER_LOCK){
                    if(linking){
                        try(android.database.Cursor c=getContentResolver().query(uri,
                                new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                            if(c==null||!c.moveToFirst()||!"Application-flags.txt".equals(c.getString(0)))
                                throw new IllegalArgumentException();
                        }
                    }
                    String remote=readFlags(uri);
                    FlagLedger merged;
                    synchronized(FLAGS_LOCK){merged=currentFlags();}
                    merged.merge(remote);
                    String packed=merged.pack();
                    if(!packed.trim().equals(remote.trim())){
                        if(!remote.equals(readFlags(uri)))throw new java.io.IOException();
                        try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                            if(out==null)throw new java.io.IOException();
                            out.write(packed.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        }
                    }
                    synchronized(FLAGS_LOCK){
                        // Preserve toggles made while the provider was reading or uploading.
                        FlagLedger latest=currentFlags();
                        latest.merge(packed);
                        SharedPreferences.Editor edit=prefs.edit().putString(LEDGER,latest.pack())
                                .putStringSet(IDS,latest.active());
                        if(linking)edit.putString(FLAGS_URI,uri.toString());
                        if(!edit.commit())throw new java.io.IOException();
                    }
                }
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    Set<String> active=prefs.getStringSet(IDS,new HashSet<>());
                    if(!flaggedJobs.equals(active)){
                        flaggedJobs.clear();flaggedJobs.addAll(active);
                        if("potential".equals(section))render();
                    }
                    if(linking)toast("Flags linked. Tap Update on Windows after the file syncs.");
                });
            }catch(Exception error){
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    if(linking||report)new AlertDialog.Builder(this).setTitle("Flags saved on phone")
                        .setMessage("Could not sync. Check file provider access and select Application-flags.txt.")
                        .setNegativeButton("Later",null).setPositiveButton("Reconnect",(d,w)->connectFlags()).show();
                    else toast("Flags saved locally. Tap Update to retry.");
                });
            }
        });
    }
    private void updateFromSource() {
        if(importing)return;
        if(prefs.contains(FLAGS_URI))syncKnownFlags(true);
        String remembered=prefs.getString("dataUri",null);
        Uri uri=remembered==null?null:Uri.parse(remembered);
        if(isDocumentUri(uri)&&hasReadGrant(uri)){importData(uri,false);return;}
        connectSource();
    }
    private void connectSource() {
        new AlertDialog.Builder(this).setTitle("Connect data file")
            .setMessage("Select your job-search-data.json from local storage or a cloud provider. Update rereads the selected file when Android grants ongoing access.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Choose file",(dialog,which)->chooseData())
            .show();
    }
    private void chooseData() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {startActivityForResult(intent,DATA_PICKER);}
        catch(Exception error){toast("No file picker is available.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent intent) {
        super.onActivityResult(request,result,intent);
        if(request==FLAGS_PICKER){
            if(result!=RESULT_OK||intent==null||intent.getData()==null)return;
            Uri target=intent.getData();
            if(!isDocumentUri(target)){toast("Choose the shared flags file.");return;}
            int rights=intent.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if((rights&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0){toast("Choose a writable shared flags file.");return;}
            try{getContentResolver().takePersistableUriPermission(target,rights);}
            catch(SecurityException e){toast("Your file provider may ask you to reconnect.");}
            syncFlags(target,true,true);
            return;
        }
        if (request == INSTALL_SETTINGS) {
            resumePendingInstall();
            return;
        }
        if (request == APK_PICKER) {
            if (result == RESULT_OK && intent != null && intent.getData() != null) {
                connectApkSource(intent.getData());
            }
            return;
        }
        if(request!=DATA_PICKER||result!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri uri=intent.getData();
        if(!isDocumentUri(uri)) {
            new AlertDialog.Builder(this).setTitle("Select a data file")
                .setMessage("Choose an accessible JSON document from the file picker.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Try again",(dialog,which)->chooseData()).show();
            return;
        }
        try {getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
        catch(SecurityException ignored) {}
        boolean persist=hasReadGrant(uri);
        if(!persist) {
            new AlertDialog.Builder(this).setTitle("File access could not be saved")
                .setMessage("Android can read this file for this update, but may ask you to choose it again next time.")
                .setPositiveButton("Update now",(dialog,which)->importData(uri,false))
                .setNegativeButton("Cancel",null).show();
        } else {
            importData(uri,true);
        }
    }
    private void setImporting(boolean active) {
        importing=active;
        if(updateButton!=null) {
            updateButton.setText(active?"Updating…":"Update");
            updateButton.setEnabled(!active);
        }
    }
    private void importData(Uri uri,boolean remember) {
        if(importing)return;
        setImporting(true);
        io.execute(()->{
            try(InputStream input=getContentResolver().openInputStream(uri)) {
                if(input==null)throw new Exception("Data file unavailable.");
                JSONObject next=validate(new JSONObject(read(input)));
                String oldUri=prefs.getString("dataUri",null);
                SharedPreferences.Editor editor=prefs.edit().putString("data",next.toString());
                if(remember)editor.putString("dataUri",uri.toString());
                else if(!hasReadGrant(uri))editor.remove("dataUri");
                if(!editor.commit())throw new Exception("Could not save the update.");
                if(oldUri!=null&&!oldUri.equals(prefs.getString("dataUri",null))) {
                    try {getContentResolver().releasePersistableUriPermission(Uri.parse(oldUri),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
                    catch(SecurityException ignored) {}
                }
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    data=next;setImporting(false);render();
                    toast("Updated: "+next.optString("updatedAt"));
                    checkAppUpdate();
                });
            }catch(Exception error) {
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    setImporting(false);
                    new AlertDialog.Builder(this).setTitle("Update failed")
                        .setMessage("Could not read the data file. "+String.valueOf(error.getMessage()))
                        .setPositiveButton("Reconnect",(dialog,which)->connectSource())
                        .setNeutralButton("Check app update",(dialog,which)->checkAppUpdate())
                        .setNegativeButton("Close",null).show();
                });
            }
        });
    }
    private String installedVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException error) {
            return "Unknown";
        }
    }

    private void checkAppUpdate() {
        if (importing) return;
        String saved = prefs.getString(APK_URI_PREF, null);
        Uri uri = saved == null ? null : Uri.parse(saved);
        if (isDocumentUri(uri) && hasReadGrant(uri)) {
            inspectApk(uri, false);
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Connect app updates")
                    .setMessage("Select a signed Application Manager APK in local storage or a cloud provider. Future taps of Update will check the same file for a newer app version.")
                    .setPositiveButton("Choose APK", (dialog, which) -> chooseApk())
                    .setNegativeButton("Later", null)
                    .show();
        }
    }

    private void chooseApk() {
        if (importing) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Some cloud providers report APK files as generic binary documents.
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, APK_PICKER);
        } catch (Exception error) {
            toast("No file picker is available.");
        }
    }

    private void connectApkSource(Uri uri) {
        if (!isDocumentUri(uri)) {
            new AlertDialog.Builder(this)
                    .setTitle("Choose an APK file")
                    .setMessage("Select an accessible signed APK from the file picker.")
                    .setPositiveButton("Choose APK", (dialog, which) -> chooseApk())
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {}
        // The file is remembered only after its app identity and signature are verified.
        boolean persistent = hasReadGrant(uri);
        if (!persistent) {
            new AlertDialog.Builder(this)
                    .setTitle("APK access could not be saved")
                    .setMessage("Android did not grant ongoing access to this APK. You can check it now, but the app may ask you to select it again next time.")
                    .setPositiveButton("Check now", (dialog, which) -> inspectApk(uri, false))
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            inspectApk(uri, true);
        }
    }

    private void inspectApk(Uri uri, boolean remember) {
        if (importing) return;
        setImporting(true);
        io.execute(() -> {
            File temp = null;
            try {
                temp = File.createTempFile("apk-check-", ".apk", getCacheDir());
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(temp)) {
                    if (input == null) throw new Exception("APK file unavailable.");
                    byte[] buffer = new byte[8192];
                    long total = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > MAX_APK_BYTES) throw new Exception("APK exceeds the update size limit.");
                        output.write(buffer, 0, count);
                    }
                }

                PackageInfo installed = getInstalledPackage();
                PackageInfo candidate = requireMatchingApk(temp, installed);
                long installedCode = versionCode(installed);
                long candidateCode = versionCode(candidate);

                if (remember) {
                    String previous = prefs.getString(APK_URI_PREF, null);
                    if (!prefs.edit().putString(APK_URI_PREF, uri.toString()).commit()) {
                        throw new Exception("Could not save the update source.");
                    }
                    if (previous != null && !previous.equals(uri.toString())) {
                        try {
                            getContentResolver().releasePersistableUriPermission(
                                    Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (SecurityException ignored) {}
                    }
                }

                if (candidateCode <= installedCode) {
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        setImporting(false);
                        toast(remember ? "App update source connected • up to date" : "App is up to date.");
                    });
                    return;
                }

                File verified = UpdateFileProvider.updateFile(this);
                if (verified.exists() && !verified.delete()) throw new Exception("Could not replace the cached APK.");
                if (!temp.renameTo(verified)) throw new Exception("Could not save the verified APK.");
                String version = candidate.versionName == null ? Long.toString(candidateCode) : candidate.versionName;
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    setImporting(false);
                    new AlertDialog.Builder(this)
                            .setTitle("Application Manager " + version + " available")
                            .setMessage("Install the verified app update? Your saved jobs, flags and linked files will be retained.")
                            .setPositiveButton("Install update", (dialog, which) -> beginInstall())
                            .setNegativeButton("Later", null)
                            .show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    setImporting(false);
                    new AlertDialog.Builder(this)
                            .setTitle("App update check failed")
                            .setMessage(String.valueOf(error.getMessage()))
                            .setPositiveButton("Choose APK again", (dialog, which) -> chooseApk())
                            .setNegativeButton("Close", null)
                            .show();
                });
            } finally {
                if (temp != null && temp.exists()) temp.delete();
            }
        });
    }

    private PackageInfo getInstalledPackage() throws PackageManager.NameNotFoundException {
        int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        return getPackageManager().getPackageInfo(getPackageName(), flags);
    }

    private PackageInfo requireMatchingApk(File file, PackageInfo installed) throws Exception {
        int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo candidate = getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(), flags);
        if (candidate == null || !getPackageName().equals(candidate.packageName)) {
            throw new Exception("The selected APK belongs to a different app.");
        }
        Signature[] expected = signatures(installed);
        Signature[] actual = signatures(candidate);
        if (expected == null || actual == null || expected.length == 0
                || !new HashSet<>(Arrays.asList(expected)).equals(new HashSet<>(Arrays.asList(actual)))) {
            throw new Exception("The selected APK does not have this app's signing certificate.");
        }
        return candidate;
    }

    private static Signature[] signatures(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) {
            return info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        }
        return info.signatures;
    }

    private static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private void beginInstall() {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setTitle("Allow app updates")
                    .setMessage("Android needs your permission to install a verified update from Application Manager. Enable Allow from this source, then return to continue.")
                    .setPositiveButton("Open settings", (dialog, which) -> {
                        Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName()));
                        try {
                            startActivityForResult(settings, INSTALL_SETTINGS);
                        } catch (Exception error) {
                            toast("Android installation settings are unavailable.");
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        resumePendingInstall();
    }

    private void resumePendingInstall() {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            toast("App installation permission was not enabled.");
            return;
        }
        if (importing) return;
        setImporting(true);
        io.execute(() -> {
            try {
                File file = UpdateFileProvider.updateFile(this);
                PackageInfo installed = getInstalledPackage();
                PackageInfo candidate = requireMatchingApk(file, installed);
                if (versionCode(candidate) <= versionCode(installed)) {
                    throw new Exception("There is no newer verified update to install.");
                }
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    setImporting(false);
                    Uri content = Uri.parse("content://" + getPackageName() + ".updates/update.apk");
                    Intent install = new Intent(Intent.ACTION_INSTALL_PACKAGE);
                    install.setDataAndType(content, APK_MIME);
                    install.setClipData(ClipData.newRawUri("Verified update", content));
                    install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        startActivity(install);
                    } catch (Exception error) {
                        toast("Android's package installer could not be opened.");
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    setImporting(false);
                    toast(String.valueOf(error.getMessage()));
                });
            }
        });
    }

    private static String read(InputStream input) throws Exception {
        if(input==null)throw new Exception("No file selected.");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int size;
        while((size=input.read(buffer))!=-1) {if(out.size()+size>MAX_BYTES)throw new Exception("File larger than 5 MB.");out.write(buffer,0,size);}
        return out.toString("UTF-8");
    }
    private static JSONObject validate(JSONObject value) throws Exception {
        if(value.optInt("schemaVersion")!=1)throw new Exception("Invalid job data format.");
        JSONArray jobs=value.getJSONArray("jobs"),docs=value.getJSONArray("documents");
        JSONObject folders=value.optJSONObject("folders");
        if(jobs.length()>2000||docs.length()>500)throw new Exception("Too many records.");
        if(folders!=null) {
            for(String category:new String[]{"resumes","coverLetters"}) {
                String folder=folders.optString(category);
                if(!folder.isEmpty()&&!isSafeUrl(folder))throw new Exception("Invalid document folder link.");
            }
        }
        Set<String> ids=new HashSet<>();
        for(int i=0;i<jobs.length();i++) {
            JSONObject item=jobs.getJSONObject(i);validateRecord(item,ids);
            String category=item.optString("category");if((!category.equals("applied")&&!category.equals("potential"))||item.optString("company").isEmpty()||item.optString("status").isEmpty())throw new Exception("Incomplete job record.");
        }
        for(int i=0;i<docs.length();i++) {
            JSONObject item=docs.getJSONObject(i);validateRecord(item,ids);
            String category=item.optString("category");if((!category.equals("resumes")&&!category.equals("coverLetters"))||!isSafeUrl(item.optString("url")))throw new Exception("Incomplete document record.");
        }
        return value;
    }
    private static void validateRecord(JSONObject record,Set<String> ids) throws Exception {
        String id=record.optString("id"),url=record.optString("url");
        if(id.isEmpty()||!ids.add(id)||record.optString("title").isEmpty()||(!url.isEmpty()&&!isSafeUrl(url)))throw new Exception("Invalid or duplicate record.");
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){io.shutdown();super.onDestroy();}
}
