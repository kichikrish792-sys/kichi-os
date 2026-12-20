package com.kichi.os;

import android.app.Activity;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.*;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import java.io.*;

public class MainActivity extends Activity implements SensorEventListener {
    FrameLayout root,desk;
    LinearLayout menu,tools,dock,keyboard;
    GridLayout grid;
    EditText query;
    View cursor;
    SharedPreferences prefs;
    final Map<String,Runnable> actions=new LinkedHashMap<>();
    final Map<String,String> labels=new LinkedHashMap<>();
    final List<Pane> panes=new ArrayList<>();
    final Set<String> pins=new HashSet<>();
    SensorManager sensors;
    Sensor rotation;
    float[] zero;
    boolean pointing,stereo;
    WebView camera;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    void say(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    LinearLayout row(boolean vertical){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(vertical?1:0);
        return l;
    }
    void surface(View v,int color){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color); bg.setCornerRadius(dp(13)); bg.setStroke(dp(1),0x404ba99d);
        v.setBackground(bg); v.setClipToOutline(true);
    }
    TextView key(ViewGroup group,String s,Runnable action){
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(14); t.setGravity(Gravity.CENTER);
        t.setTextColor(0xffb5fae6); t.setPadding(dp(12),0,dp(12),0);
        t.setMinHeight(dp(44)); t.setMinWidth(dp(40));
        t.setBackgroundResource(android.R.drawable.list_selector_background);
        t.setOnClickListener(v->action.run());
        group.addView(t); return t;
    }
    HorizontalScrollView strip(LinearLayout line){
        HorizontalScrollView h=new HorizontalScrollView(this);
        h.addView(line); surface(h,0xf0172c39); return h;
    }
    void showMenu(boolean open){
        menu.setVisibility(open?0:8);
        if(open){menu.bringToFront();cursor.bringToFront();}
        else hideIme();
    }
    void hideIme(){getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);}
    String asset(String path)throws Exception{
        try(InputStream in=getAssets().open(path);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1)bytes.write(b,0,n);
            return bytes.toString("UTF-8");
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("desk",0);
        pins.addAll(prefs.getStringSet("dock",new HashSet<>(Arrays.asList("Google","YouTube","Maps"))));
        sensors=getSystemService(SensorManager.class);
        rotation=sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if(rotation==null)rotation=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        root=new FrameLayout(this){
            @Override protected void dispatchDraw(Canvas c){
                if(!stereo){super.dispatchDraw(c);return;}
                for(int i=0;i<2;i++){
                    c.save();c.translate(i*getWidth()/2f,0);
                    c.scale(.5f,1);c.clipRect(0,0,getWidth(),getHeight());
                    super.dispatchDraw(c);c.restore();
                }
                postInvalidateDelayed(40);
            }
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                if(!stereo)return super.dispatchTouchEvent(e);
                MotionEvent copy=MotionEvent.obtain(e);
                copy.setLocation((e.getX()*2)%getWidth(),e.getY());
                boolean result=super.dispatchTouchEvent(copy);copy.recycle();return result;
            }
        };
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff153848,0xff070e19}));
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(root);
        LinearLayout workspace=row(true);root.addView(workspace,-1,-1);
        tools=row(false);dock=row(false);desk=new FrameLayout(this);
        workspace.addView(strip(tools),-1,dp(46));
        workspace.addView(desk,new LinearLayout.LayoutParams(-1,0,1));
        workspace.addView(strip(dock),-1,dp(46));
        key(tools,"Kichi OS  ▦",()->showMenu(!menu.isShown()));
        key(tools,"WebXR",()->{stopCamera();if(checkSelfPermission("android.permission.CAMERA")==0)open("WebXR","local:xr.html");else requestPermissions(new String[]{"android.permission.CAMERA"},6);});
        key(tools,"Camera / MR",this::toggleCamera);
        key(tools,"VR",()->{stereo=!stereo;root.invalidate();say("Back exits split view");});
        key(tools,"Head",this::head);
        key(tools,"Keys",this::keys);
        key(tools,"Trading",this::trade);
        key(tools,"Cinema",()->{Pane p=top();if(p==null)p=open("YouTube","https://m.youtube.com");p.cinema();});
        key(tools,"PC",()->open("PC","local:mirror.html"));
        key(tools,"Bluetooth",()->launch(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
        menu=row(true);menu.setClickable(true);surface(menu,0xfa102330);
        desk.addView(menu,-1,-1);
        LinearLayout line=row(false);menu.addView(line,-1,dp(52));
        query=new EditText(this);query.setHint("Search apps or web");query.setSingleLine();
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        line.addView(query,new LinearLayout.LayoutParams(0,-1,1));
        key(line,"Go",this::search);key(line,"தமிழ்",()->voice("ta-IN"));key(line,"EN",()->voice("en-IN"));
        query.setOnEditorActionListener((v,id,e)->{search();return true;});
        key(menu,"Hold an app to pin or unpin",()->say("Favourites appear below")).setTextSize(12);
        ScrollView scroll=new ScrollView(this);grid=new GridLayout(this);scroll.addView(grid);menu.addView(scroll,-1,-1);
        query.addTextChangedListener(new TextWatcher(){
            public void onTextChanged(CharSequence s,int a,int b,int c){render();}
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){}
        });
        cursor=new View(this);surface(cursor,0xff70ffda);cursor.setVisibility(8);
        root.addView(cursor,dp(16),dp(16));
        desk.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot){render();for(Pane p:panes)p.fit();}
        });
    }
    void launch(Intent i){try{startActivity(i);}catch(Exception e){say("No compatible app found");}}
    void search(){
        String q=query.getText().toString().trim();
        for(String id:labels.keySet())if(labels.get(id).equalsIgnoreCase(q)){actions.get(id).run();return;}
        open("Search",address(q));
    }
    String address(String q){
        q=q.trim();
        if(q.matches("(?i)(https://)?[a-z0-9.-]+[.][a-z]{2,}(/.*)?"))return q.startsWith("https://")?q:"https://"+q;
        return "https://www.google.com/search?q="+Uri.encode(q);
    }
    void voice(String lang){
        try{startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM),7);}
        catch(Exception e){say("Install a speech recognizer for "+lang);}
    }
    @Override protected void onActivityResult(int code,int result,Intent i){
        super.onActivityResult(code,result,i);
        if(code==7&&result==RESULT_OK&&i!=null){
            ArrayList<String> a=i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(a!=null&&!a.isEmpty()){showMenu(true);query.setText(a.get(0));}
        }
    }
    void scan(){
        actions.clear();labels.clear();
        PackageManager pm=getPackageManager();
        List<ResolveInfo> list=new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));
        Collections.sort(list,new ResolveInfo.DisplayNameComparator(pm));
        for(ResolveInfo a:list){
            String pkg=a.activityInfo.packageName;
            if(pkg.equals(getPackageName())||!a.activityInfo.exported)continue;
            ComponentName c=new ComponentName(pkg,a.activityInfo.name);
            String id=c.flattenToString();
            labels.put(id,a.loadLabel(pm).toString());
            actions.put(id,()->launch(Intent.makeMainActivity(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        }
        try{
            JSONObject data=new JSONObject(asset("free-apps.json"));
            JSONArray apps=data.getJSONArray("apps");
            for(int i=0;i<apps.length();i++){
                JSONObject a=apps.getJSONObject(i);String name=a.getString("name"),url=a.getString("url");
                boolean external=a.optString("mode").equals("native-preferred");
                labels.put(name,name);
                actions.put(name,()->{if(external)launch(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));else open(name,url);});
            }
            labels.put("Weather","Chennai weather");
            actions.put("Weather",()->open("Weather","local:weather.html"));
        }catch(Exception e){say("Cannot read catalogue");}
        render();refreshDock();
    }
    void render(){
        grid.removeAllViews();int cols=Math.max(2,desk.getWidth()/dp(142));grid.setColumnCount(cols);
        String term=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        for(String id:labels.keySet()){
            String name=labels.get(id);
            if(!name.toLowerCase(Locale.ROOT).contains(term))continue;
            TextView t=key(grid,(pins.contains(id)?"★ ":"")+name+(id.contains("/")?"\nApp":"\nShortcut"),actions.get(id));
            t.setWidth(desk.getWidth()/cols);t.setHeight(dp(68));t.setMaxLines(3);
            t.setOnLongClickListener(v->{
                if(!pins.remove(id))pins.add(id);
                prefs.edit().putStringSet("dock",new HashSet<>(pins)).apply();render();refreshDock();return true;
            });
        }
    }
    void refreshDock(){
        dock.removeAllViews();key(dock,"Apps",()->showMenu(!menu.isShown()));
        for(Pane p:panes)key(dock,(p.isShown()?"• ":"↑ ")+p.name,p::activate);
        for(String id:new TreeSet<>(pins))if(actions.containsKey(id))key(dock,"★ "+labels.get(id),actions.get(id));
    }
    Pane top(){
        for(int i=desk.getChildCount()-1;i>=0;i--){
            View v=desk.getChildAt(i);if(v instanceof Pane&&v.isShown())return (Pane)v;
        }return null;
    }
    Pane open(String name,String url){
        Pane p=new Pane(name,url);panes.add(p);desk.addView(p);p.activate();p.fit();return p;
    }
    void trade(){
        boolean wide=desk.getWidth()>desk.getHeight();
        int w=desk.getWidth()/(wide?2:1),h=desk.getHeight()/(wide?1:2);
        open("TradingView","https://www.tradingview.com").place(0,0,w,h);
        open("Screener","https://www.screener.in").place(wide?w:0,wide?0:h,w,h);
    }
    void drag(View handle,View panel,boolean resize){
        handle.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int left,up,w,h;
            public boolean onTouch(View v,MotionEvent e){
                if(e.getAction()==0){
                    x=e.getRawX();y=e.getRawY();left=(int)panel.getX();up=(int)panel.getY();
                    w=panel.getWidth();h=panel.getHeight();panel.bringToFront();
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }else if(e.getAction()==2){
                    int dx=(int)(e.getRawX()-x),dy=(int)(e.getRawY()-y);
                    if(panel instanceof Pane){
                        Pane p=(Pane)panel;
                        if(resize)p.place(left,up,w+dx,h+dy);else p.place(left+dx,up+dy,w,h);
                    }else{
                        panel.setX(Math.max(0,Math.min(root.getWidth()-w,left+dx)));
                        panel.setY(Math.max(0,Math.min(root.getHeight()-h,up+dy)));
                    }
                }else if(panel instanceof Pane)((Pane)panel).save();
                return true;
            }
        });
    }
    class Pane extends LinearLayout {
        String name,slot;WebView web;LinearLayout nav;EditText url;
        int x,y,w,h;boolean full;
        Pane(String title,String initial){
            super(MainActivity.this);name=title;slot=name+"."+getResources().getConfiguration().orientation;
            int n=0;for(Pane p:panes)if(p.name.equals(name))n++;
            slot+="."+n;
            x=prefs.getInt(slot+"x",dp(16)*(panes.size()%4));y=prefs.getInt(slot+"y",x);
            w=prefs.getInt(slot+"w",Math.min(dp(580),desk.getWidth()));h=prefs.getInt(slot+"h",Math.min(dp(560),desk.getHeight()));
            setOrientation(1);surface(this,0xff142733);
            LinearLayout bar=row(false);addView(bar,-1,dp(42));
            TextView label=key(bar,"⠿ "+title,()->{});label.setSingleLine();
            label.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));drag(label,this,false);
            key(bar,"−",()->{setVisibility(GONE);web.onPause();refreshDock();});
            key(bar,"□",this::cinema);key(bar,"×",this::close);
            drag(key(bar,"◢",()->{}),this,true);
            boolean local=initial.startsWith("local:");
            web=local?localPage(initial.substring(6),false):new WebView(MainActivity.this);
            nav=row(false);
            if(!local){
                addView(nav,-1,dp(44));
                key(nav,"‹",()->{if(web.canGoBack())web.goBack();else web.reload();});
                url=new EditText(MainActivity.this);url.setSingleLine();url.setTextSize(13);url.setSelectAllOnFocus(true);
                url.setImeOptions(EditorInfo.IME_ACTION_GO);url.setText(initial);
                nav.addView(url,new LinearLayout.LayoutParams(0,-1,1));
                Runnable go=()->{web.loadUrl(address(url.getText().toString()));hideIme();web.requestFocus();};
                key(nav,"Go",go);url.setOnEditorActionListener((v,id,e)->{go.run();return true;});
                key(nav,"↗",()->{String link=web.getUrl();if(link!=null&&link.startsWith("https://"))launch(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));});
                configure(web);web.setWebChromeClient(new WebChromeClient());
                web.setWebViewClient(new WebViewClient(){
                    public boolean shouldOverrideUrlLoading(WebView v,String s){return !s.startsWith("https://");}
                    public void onPageStarted(WebView v,String s,Bitmap icon){url.setText(s);}
                });
                web.loadUrl(initial);
            }
            addView(web,new LinearLayout.LayoutParams(-1,0,1));
        }
        void activate(){showMenu(false);setVisibility(VISIBLE);bringToFront();web.onResume();web.requestFocus();refreshDock();}
        void close(){save();panes.remove(this);desk.removeView(this);removeView(web);web.destroy();refreshDock();}
        void cinema(){full=!full;nav.setVisibility(full?GONE:VISIBLE);fit();}
        void place(int a,int b,int width,int height){x=a;y=b;w=width;h=height;fit();}
        void fit(){
            int W=desk.getWidth(),H=desk.getHeight();if(W<=0||H<=0)return;
            int width=full?W:Math.min(W,Math.max(dp(235),w)),height=full?H:Math.min(H,Math.max(dp(150),h));
            setX(full?0:Math.max(0,Math.min(W-width,x)));setY(full?0:Math.max(0,Math.min(H-height,y)));
            setLayoutParams(new FrameLayout.LayoutParams(width,height));
        }
        void save(){prefs.edit().putInt(slot+"x",x).putInt(slot+"y",y).putInt(slot+"w",w).putInt(slot+"h",h).apply();}
    }
    void keys(){
        if(keyboard!=null){root.removeView(keyboard);keyboard=null;return;}
        hideIme();keyboard=row(true);surface(keyboard,0xfa162e3f);
        LinearLayout bar=row(false);keyboard.addView(bar,-1,dp(36));
        TextView handle=key(bar,"⠿  Move keyboard",()->{});handle.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
        drag(handle,keyboard,false);key(bar,"×",this::keys);
        for(String line:new String[]{"1234567890","qwertyuiop","asdfghjkl","zxcvbnm./","⌫ ⏎"}){
            LinearLayout r=row(false);keyboard.addView(r,-1,dp(35));
            for(char c:line.toCharArray()){
                TextView t=key(r,c==' '?"Space":String.valueOf(c),()->type(c));
                t.setPadding(0,0,0,0);t.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
            }
        }
        root.addView(keyboard,new FrameLayout.LayoutParams(Math.min(dp(480),root.getWidth()),-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        cursor.bringToFront();
    }
    void type(char c){
        View v=getCurrentFocus();if(v==null)return;
        if(c=='⏎'||c=='⌫'){
            int k=c=='⏎'?KeyEvent.KEYCODE_ENTER:KeyEvent.KEYCODE_DEL;
            v.dispatchKeyEvent(new KeyEvent(0,k));v.dispatchKeyEvent(new KeyEvent(1,k));return;
        }
        InputConnection input=v.onCreateInputConnection(new EditorInfo());
        if(input!=null)input.commitText(String.valueOf(c),1);else say("Select a text box first");
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.isCtrlPressed()&&e.getAction()==0){
            if(e.getKeyCode()==KeyEvent.KEYCODE_L){showMenu(true);query.requestFocus();query.selectAll();return true;}
            if(e.getKeyCode()==KeyEvent.KEYCODE_W&&top()!=null){top().close();return true;}
        }
        return super.dispatchKeyEvent(e);
    }
    void configure(WebView w){
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    }
    static final String ORIGIN="https://appassets.androidplatform.net/";
    WebView localPage(String file,boolean tracking){
        WebView w=new WebView(this);configure(w);
        w.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,String s){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                String s=req.getUrl().toString();
                if(file.equals("weather.html")&&s.startsWith("https://api.open-meteo.com/v1/forecast?"))return null;
                if(s.startsWith(ORIGIN)){
                    String path=req.getUrl().getPath().substring(1);
                    if(path.equals(file)||(tracking&&path.matches("vision/[a-zA-Z0-9_.-]+"))){
                        String mime=path.endsWith("html")?"text/html":path.endsWith("wasm")?"application/wasm":path.endsWith("js")?"text/javascript":"application/octet-stream";
                        try{return new WebResourceResponse(mime,null,getAssets().open(path));}catch(Exception ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","utf-8",null);
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            public void onPermissionRequest(PermissionRequest r){
                if((tracking||file.equals("xr.html"))&&"https".equals(r.getOrigin().getScheme())&&"appassets.androidplatform.net".equals(r.getOrigin().getHost())&&checkSelfPermission("android.permission.CAMERA")==0
                    &&Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                    r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});else r.deny();
            }
        });
        if(file.equals("xr.html"))w.addJavascriptInterface(new Object(){
            @JavascriptInterface public void fallback(){runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                for(Pane p:new ArrayList<>(panes))if(p.web==w){
                    p.close();if(camera==null)toggleCamera();say("WebXR unavailable · camera overlay enabled");break;
                }
            });}
        },"Workspace");
        if(tracking)w.addJavascriptInterface(new Object(){
            @JavascriptInterface public void hand(float x,float y,int kind){
                runOnUiThread(()->{if(camera!=w)return;
                    if(kind==2)showMenu(!menu.isShown());
                    else if(kind<0){if(!pointing)cursor.setVisibility(8);}
                    else if(!pointing)aim(x,y,kind==1);
                });
            }
        },"Pointer");
        w.loadUrl(ORIGIN+file);return w;
    }
    void toggleCamera(){
        if(camera!=null){stopCamera();return;}
        if(checkSelfPermission("android.permission.CAMERA")!=0){requestPermissions(new String[]{"android.permission.CAMERA"},5);return;}
        camera=localPage("camera.html",true);root.addView(camera,0,new FrameLayout.LayoutParams(-1,-1));
        showMenu(false);say("Palm 2 seconds for apps · pinch to select");
    }
    void stopCamera(){
        if(camera!=null){root.removeView(camera);camera.destroy();camera=null;}
        if(!pointing)cursor.setVisibility(8);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(grants.length>0&&grants[0]==0){if(request==5)toggleCamera();else if(request==6)open("WebXR","local:xr.html");}
        else say("Camera permission declined");
    }
    void aim(float u,float v,boolean click){
        if(!hasWindowFocus()||Float.isNaN(u)||Float.isNaN(v))return;
        float x=root.getPaddingLeft()+Math.max(0,Math.min(1,u))*(root.getWidth()-root.getPaddingLeft()-root.getPaddingRight());
        float y=root.getPaddingTop()+Math.max(0,Math.min(1,v))*(root.getHeight()-root.getPaddingTop()-root.getPaddingBottom());
        cursor.setVisibility(0);cursor.bringToFront();cursor.setX(x-dp(8));cursor.setY(y-dp(8));
        if(click){
            long now=SystemClock.uptimeMillis();
            for(int action:new int[]{0,1}){
                MotionEvent e=MotionEvent.obtain(now,now+action,action,stereo?x/2:x,y,0);
                root.dispatchTouchEvent(e);e.recycle();
            }
        }
    }
    float anchorX,anchorY;long since;boolean fired;
    void head(){
        if(rotation==null){say("No rotation sensor");return;}
        pointing=!pointing;zero=null;since=0;fired=true;
        if(pointing){sensors.registerListener(this,rotation,SensorManager.SENSOR_DELAY_GAME);say("Move to aim, hold still 1.6 seconds to click");}
        else{sensors.unregisterListener(this);cursor.setVisibility(8);}
    }
    public void onAccuracyChanged(Sensor s,int accuracy){}
    public void onSensorChanged(SensorEvent event){
        if(!pointing)return;
        float[] r=new float[9],delta=new float[3];
        SensorManager.getRotationMatrixFromVector(r,event.values);
        if(zero==null){zero=r;anchorX=anchorY=.5f;}
        SensorManager.getAngleChange(delta,r,zero);
        float x=delta[2],y=delta[1];
        switch(getWindowManager().getDefaultDisplay().getRotation()){
            case 1:float t=x;x=y;y=-t;break;
            case 2:x=-x;y=-y;break;
            case 3:float a=x;x=-y;y=a;break;
        }
        x=.5f+x*1.5f;y=.5f+y*1.5f;
        long now=SystemClock.uptimeMillis();
        if(Math.hypot(x-anchorX,y-anchorY)>.035){anchorX=x;anchorY=y;since=now;fired=false;}
        boolean click=!fired&&now-since>1600;if(click)fired=true;
        aim(x,y,click);
    }
    @Override public void onBackPressed(){
        if(stereo){stereo=false;root.invalidate();}
        else if(keyboard!=null)keys();
        else if(menu.isShown()&&(!panes.isEmpty()||camera!=null))showMenu(false);
        else if(top()!=null){Pane p=top();if(p.full)p.cinema();else if(p.web.canGoBack())p.web.goBack();else p.close();}
        else if(camera!=null){stopCamera();showMenu(true);}
        else super.onBackPressed();
    }
    @Override protected void onResume(){super.onResume();scan();for(Pane p:panes)if(p.getVisibility()==0)p.web.onResume();}
    @Override protected void onPause(){
        if(pointing)head();stopCamera();
        for(Pane p:panes){p.save();p.web.onPause();}
        super.onPause();
    }
    @Override protected void onDestroy(){for(Pane p:new ArrayList<>(panes))p.close();super.onDestroy();}
}
