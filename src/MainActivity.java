package app.threelocations;

import android.app.*;
import android.os.Bundle;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.io.IOException;

public final class MainActivity extends Activity {
    static final int INK=0xff153934, GREEN=0xff14665b, GRAY=0xff546b68, WHITE=0xffffffff;
    static final String[] ROLES={"我的出发点","对方出发点","见面地点"};
    final Meeting meeting = new Meeting();
    final TextView[] values = new TextView[3], distances = new TextView[2];
    final LinearLayout[] rows = new LinearLayout[3];
    MapView map;
    TextView hint, online, locateButton;
    Locator locator;
    Geo devicePosition;
    final String[] names = new String[3];
    PlaceSearch search;
    TripPanel trips;
    private boolean autoLocate;

    int dp(int v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    void tip(String msg) { Toast.makeText(this,msg,Toast.LENGTH_SHORT).show(); }

    GradientDrawable box(int color,int radius) {
        GradientDrawable b = new GradientDrawable();
        b.setColor(color);
        b.setCornerRadius(dp(radius));
        return b;
    }

    LinearLayout stack(boolean vertical) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    TextView text(String label,int size,int color,boolean bold) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView action(String label,View.OnClickListener callback) {
        TextView v = text(label,14,GREEN,true);
        v.setGravity(Gravity.CENTER);
        v.setMinWidth(dp(48));
        v.setMinHeight(dp(44));
        v.setPadding(dp(7),0,dp(7),0);
        v.setBackgroundResource(android.R.drawable.list_selector_background);
        v.setOnClickListener(callback);
        return v;
    }

    LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(0,-2,1); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (android.os.Build.VERSION.SDK_INT>=35)
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(INK);
        getWindow().setNavigationBarColor(INK);
        CityIndex cityIndex;
        try { cityIndex = new CityIndex(getAssets().open("cities.bin")); }
        catch (IOException e) { throw new IllegalStateException(e); }
        LinearLayout root = stack(true);
        root.setBackgroundColor(WHITE);
        root.setOnApplyWindowInsetsListener((v,insets) -> {
            if (android.os.Build.VERSION.SDK_INT>=35) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }
            return insets;
        });
        LinearLayout bar = stack(false);
        bar.setPadding(dp(14),0,dp(6),0);
        bar.addView(text("三个位置",21,INK,true),fill());
        online = action("矢量图",v -> switchMap());
        bar.addView(online);
        bar.addView(action("总览",v -> map.fit()));
        bar.addView(action("清空",v -> new AlertDialog.Builder(this)
                .setMessage("清空所有已选位置？").setNegativeButton("取消",null)
                .setPositiveButton("清空位置",(d,w)->{locator.stop(); trips.changed(); meeting.clear(); java.util.Arrays.fill(names,null); refresh();}).show()));
        root.addView(bar,-1,dp(52));
        FrameLayout frame = new FrameLayout(this);
        map = new MapView(this);
        search = new PlaceSearch(cityIndex,map.tiles::findPlaces);
        frame.addView(map,-1,-1);
        locateButton = action("定位",v -> {
            if (locator.pending()) return;
            if (meeting.points[0]==null) locator.start();
            else new AlertDialog.Builder(this).setMessage("用当前定位替换我的出发点？")
                .setNegativeButton("取消",null).setPositiveButton("重新定位",(d,w)->locator.start()).show();
        });
        locateButton.setBackground(box(WHITE,14));
        locateButton.setElevation(dp(3));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);
        lp.rightMargin=dp(10);
        lp.bottomMargin=dp(23);
        frame.addView(locateButton,lp);
        locator = new Locator(this);
        LinearLayout zoom = stack(true);
        zoom.setBackground(box(0xfaffffff,14));
        zoom.setElevation(dp(3));
        for (int step : new int[]{1,-1}) {
            TextView b = action(step==1 ? "＋" : "−",v -> map.scale(step,map.getWidth()/2f,map.getHeight()/2f));
            b.setTextSize(22);
            b.setContentDescription(step==1 ? "放大" : "缩小");
            zoom.addView(b);
        }
        FrameLayout.LayoutParams zp = new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.CENTER_VERTICAL);
        zp.rightMargin=dp(10);
        frame.addView(zoom,zp);
        root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout panel = stack(true);
        panel.setPadding(dp(12),0,dp(12),dp(10));
        trips=new TripPanel(this);
        hint = text("",13,GREEN,true);
        hint.setMinHeight(dp(32));
        trips.controls(panel);
        for (int i=0; i<3; i++) addRow(panel,i);
        trips.recommendationBar(panel);
        LinearLayout summary = stack(false);
        for (int i=0; i<2; i++) {
            LinearLayout card = stack(true);
            card.setBackground(box(i==0 ? 0xffe6f4ed : 0xffeeeffe,14));
            card.setPadding(dp(12),dp(9),dp(6),dp(9));
            card.addView(text(i==0 ? "我 → 见面地点" : "对方 → 见面地点",12,GRAY,false));
            distances[i]=text("",19,MapView.COLORS[i],true);
            distances[i].setSingleLine(true);
            distances[i].setAutoSizeTextTypeUniformWithConfiguration(12,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            card.addView(distances[i],-1,dp(30));
            LinearLayout.LayoutParams params = fill();
            params.setMargins(dp(2),dp(7),dp(2),0);
            summary.addView(card,params);
        }
        panel.addView(summary,-1,-2);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        int h = getResources().getConfiguration().screenHeightDp;
        root.addView(scroll,-1,dp(Math.min(388,Math.max(130,(int)(h*.55)))));
        setContentView(root);
        frame.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB) -> {
            // Keep location and zoom controls apart on short landscape screens.
            int gravity=Gravity.BOTTOM|((b-t)<dp(236) ? Gravity.START : Gravity.END);
            if (lp.gravity==gravity) return;
            lp.gravity=gravity;
            lp.leftMargin=dp(10);
            locateButton.setLayoutParams(lp);
        });
        if (state!=null) {
            trips.driving=state.getBoolean("driving");
            for (int i=0; i<3; i++) {
                double[] p = state.getDoubleArray("point"+i);
                if (p!=null) meeting.points[i] = new Geo(p[0],p[1]);
                names[i]=state.getString("name"+i);
            }
            double[] device=state.getDoubleArray("device");
            if (device!=null) devicePosition=new Geo(device[0],device[1]);
            meeting.active=state.getInt("active");
            map.cx=state.getDouble("x");
            map.cy=state.getDouble("y");
            map.zoom=state.getDouble("zoom");
            map.tiles.select(state.getInt("layer",Tiles.VECTOR));
            autoLocate=state.getBoolean("autoLocate");
        } else {
            android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
            map.tiles.select(prefs.getInt("layer",Tiles.VECTOR));
            autoLocate=true;
        }
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        if (autoLocate) {
            autoLocate=false;
            locator.start();
        }
    }

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code==Locator.REQUEST) locator.permissionResult();
    }

    @Override protected void onStop() {
        locator.stop();
        trips.cancel();
        super.onStop();
    }

    void located(Geo point, boolean approximate) {
        devicePosition=point;
        map.zoom=approximate ? 14 : 17;
        map.focus(point);
        place(0,point,approximate ? "我的位置（大致）" : "我的当前位置");
    }

    private void addRow(LinearLayout panel,int i) {
        LinearLayout row = rows[i] = stack(false);
        row.setPadding(dp(8),0,0,0);
        TextView marker = text("ABC".substring(i,i+1),14,WHITE,true);
        marker.setGravity(Gravity.CENTER);
        marker.setBackground(box(MapView.COLORS[i],16));
        row.addView(marker,dp(30),dp(30));
        LinearLayout info = stack(true);
        info.setPadding(dp(10),0,0,0);
        info.addView(text(ROLES[i],14,INK,true));
        values[i] = text("",12,GRAY,false);
        values[i].setSingleLine(true);
        values[i].setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(values[i],-1,-2);
        row.addView(info,fill());
        if (i==2) row.addView(action(getString(R.string.recommend),v -> trips.shuffle()));
        row.addView(action("搜索",v -> edit(i)));
        row.setOnClickListener(v -> {
            locator.stop();
            meeting.active=i;
            if (meeting.points[i]!=null) map.focus(meeting.points[i]);
            refresh();
        });
        panel.addView(row,-1,dp(53));
    }

    void place(int i,Geo p) {
        place(i,p,null);
    }

    void place(int i,Geo p,String name) {
        locator.stop();
        trips.changed();
        names[i]=name;
        meeting.put(i,p);
        refresh();
        if (meeting.active<0) map.fit();
    }

    void refresh() {
        online.setText(new String[]{"矢量图 ▾","标准图 ▾"}[map.tiles.mode()]);
        int a=meeting.active;
        hint.setText(a<0 ? "直线距离已更新 · 点下方位置可重选" : "点击地图设置"+ROLES[a]+" · 直线距离");
        for (int i=0; i<3; i++) {
            Geo p=meeting.points[i];
            values[i].setText(p==null ? (i==a ? "等待选点" : "未设置") : (names[i]!=null ? names[i] : p.label()));
            GradientDrawable bg = box(i==a ? 0xfff4f8f7 : WHITE,12);
            if (i==a) bg.setStroke(dp(1),MapView.COLORS[i]);
            rows[i].setBackground(bg);
            if (i<2) distances[i].setText(meeting.distance(i));
        }
        trips.refresh();
        map.invalidate();
    }

    void switchMap() {
        new AlertDialog.Builder(this).setTitle("地图图层")
            .setSingleChoiceItems(new String[]{"高清矢量图 · OpenFreeMap","标准街道图 · OpenStreetMap"},
                map.tiles.mode(),(dialog,which) -> {
                    map.tiles.select(which);
                    getPreferences(MODE_PRIVATE).edit().putInt("layer",which).apply();
                    if (which!=Tiles.VECTOR) map.zoom=Math.min(19,map.zoom);
                    refresh();
                    dialog.dismiss();
                })
            .setNeutralButton(R.string.map_credits,(d,w) -> showCredits())
            .setNegativeButton("取消",null).show();
    }

    private void showCredits() {
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(R.string.map_credits).setMessage(R.string.map_sources)
            .setPositiveButton(android.R.string.ok,null).show();
        TextView message=dialog.findViewById(android.R.id.message);
        if (message!=null) android.text.util.Linkify.addLinks(message,android.text.util.Linkify.WEB_URLS);
    }

    void edit(int slot) {
        locator.stop();
        new SearchDialog(this,slot).show();
    }

    EditText field(String name) {
        EditText input = new EditText(this);
        input.setHint(name);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|InputType.TYPE_NUMBER_FLAG_SIGNED);
        return input;
    }

    void coordinates(int i) {
        LinearLayout form = stack(true);
        form.setPadding(dp(22),dp(8),dp(22),0);
        form.addView(text("WGS84 · 十进制度",12,GRAY,false));
        EditText lat=field("纬度 −85.0511 至 85.0511"), lon=field("经度 −180 至 180");
        form.addView(lat,-1,-2);
        form.addView(lon,-1,-2);
        if (meeting.points[i]!=null) {
            lat.setText(Double.toString(meeting.points[i].lat));
            lon.setText(Double.toString(meeting.points[i].lon));
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(ROLES[i]).setView(form)
                .setNegativeButton("取消",null).setPositiveButton("确定",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                Geo p = new Geo(Double.parseDouble(lat.getText().toString()), Double.parseDouble(lon.getText().toString()));
                if (Math.abs(p.lat)>85.05112878) throw new IllegalArgumentException();
                map.zoom=17;
                map.focus(p);
                place(i,p);
                dialog.dismiss();
            } catch (IllegalArgumentException e) {
                lat.setError("请检查经纬度范围");
                lat.requestFocus();
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        for (int i=0; i<3; i++) {
            Geo p = meeting.points[i];
            state.putString("name"+i,names[i]);
            if (p!=null) state.putDoubleArray("point"+i,new double[]{p.lat,p.lon});
        }
        if (devicePosition!=null) state.putDoubleArray("device",new double[]{devicePosition.lat,devicePosition.lon});
        state.putBoolean("autoLocate",locator.pending());
        state.putBoolean("driving",trips.driving);
        state.putInt("active",meeting.active);
        state.putDouble("x",map.cx);
        state.putDouble("y",map.cy);
        state.putDouble("zoom",map.zoom);
        state.putInt("layer",map.tiles.mode());
    }

    @Override protected void onDestroy() {
        if (map!=null) map.tiles.close();
        if (locator!=null) locator.stop();
        trips.close();
        search.close();
        super.onDestroy();
    }
}
