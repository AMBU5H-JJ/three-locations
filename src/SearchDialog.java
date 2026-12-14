package app.threelocations;

import android.app.AlertDialog;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Future;
import static app.threelocations.MainActivity.*;

final class SearchDialog {
    private final MainActivity host;
    private final int slot;
    private final Geo origin;
    private final boolean useLocation;
    private final EditText input;
    private final TextView status;
    private final LinearLayout results;
    private final AlertDialog dialog;
    private Future<?> request;
    private int revision;

    SearchDialog(MainActivity host,int slot) {
        this.host=host;
        this.slot=slot;
        useLocation=host.devicePosition!=null;
        origin=useLocation ? host.devicePosition : Geo.fromWorld(host.map.cx,host.map.cy);
        LinearLayout body=host.stack(true);
        body.setPadding(host.dp(18),host.dp(12),host.dp(18),0);
        LinearLayout bar=host.stack(false);
        input=new EditText(host);
        input.setSingleLine(true);
        input.setHint("饭店、商场、地址…");
        input.setTextSize(16);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        bar.addView(input,host.fill());
        TextView go=host.action("搜索",v -> search());
        go.setTextColor(WHITE);
        go.setBackground(host.box(GREEN,12));
        bar.addView(go);
        body.addView(bar,-1,-2);
        status=host.text("",13,GRAY,false);
        status.setPadding(0,host.dp(10),0,host.dp(8));
        body.addView(status,-1,-2);
        results=host.stack(true);
        ScrollView scroll=new ScrollView(host);
        scroll.addView(results);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        body.addView(host.text("© OpenStreetMap contributors · 搜索词会发送至 Nominatim",11,GRAY,false));
        dialog=new AlertDialog.Builder(host).setTitle("搜索"+ROLES[slot]).setView(body)
                .setNegativeButton("取消",null)
                .setNeutralButton("用经纬度",(d,w) -> host.coordinates(slot)).create();
        input.setOnEditorActionListener((v,id,e) -> {
            if (id!=EditorInfo.IME_ACTION_SEARCH) return false;
            search();
            return true;
        });
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) { reset(); }
        });
        dialog.setOnDismissListener(d -> cancel());
        reset();
    }

    void show() {
        input.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }

    private void cancel() {
        revision++;
        if (request!=null) request.cancel(true);
    }

    private void reset() {
        cancel();
        results.removeAllViews();
        status.setText("可用中文搜城市。海外店铺建议用当地店名和城市名");
    }

    private void search() {
        String term=input.getText().toString().trim();
        if (term.isEmpty()) { input.setError("请输入地点名称"); return; }
        if (term.length()>160) { input.setError("请缩短搜索词"); return; }
        reset();
        int id=revision;
        host.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        status.setText("正在查找地点…");
        request=host.search.submit(term,origin,(places,error) -> {
            if (id!=revision || !dialog.isShowing() || host.isDestroyed()) return;
            render(term,places,error);
        });
    }

    private void render(String term,List<PlaceSearch.Place> places,boolean error) {
        if (places.isEmpty()) {
            String msg=error ? "搜索服务暂不可用，请稍后重试" : "无匹配结果，可尝试当地名称和城市名";
            List<PlaceSearch.Place> local=new ArrayList<>();
            CityIndex index=host.cityIndex;
            for (int i:index.find(term)) {
                String us=index.usNames.get(i);
                String detail=us.isEmpty() ? "城市参考点" : us+" · 美国";
                local.add(new PlaceSearch.Place(index.names.get(i),detail+" · "+index.cities.get(i).label(),index.cities.get(i),true));
            }
            places=PlaceSearch.sorted(local,origin);
            status.setText(msg+(places.isEmpty() ? "，也可在地图上选点" : "。以下为城市参考点"));
        } else status.setText(useLocation ? "按距我的位置从近到远排列" : "按距地图中心从近到远排列");
        for (int i=0;i<Math.min(15,places.size());i++) {
            PlaceSearch.Place place=places.get(i);
            LinearLayout row=host.stack(true);
            row.setPadding(0,host.dp(10),0,host.dp(10));
            LinearLayout title=host.stack(false);
            title.addView(host.text(place.title,16,INK,true),host.fill());
            double km=origin.km(place.point);
            String distance=km<1 ? Math.round(km*1000)+" 米" : String.format(Locale.ROOT,"%.1f 公里",km);
            title.addView(host.text("  "+distance,12,GREEN,true));
            row.addView(title,-1,-2);
            TextView address=host.text(place.address,13,GRAY,false);
            address.setMaxLines(3);
            address.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(address,-1,-2);
            row.setOnClickListener(v -> {
                host.map.zoom=place.city ? 12 : 17;
                host.map.focus(place.point);
                host.place(slot,place.point,place.title);
                dialog.dismiss();
            });
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            results.addView(row,-1,-2);
        }
    }
}
