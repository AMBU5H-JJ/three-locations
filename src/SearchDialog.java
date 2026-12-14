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
        input.setHint(R.string.search_hint);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setTextSize(16);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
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
        body.addView(host.text(host.getString(R.string.search_privacy),11,GRAY,false));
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
        status.setText(host.map.tiles.mode()==Tiles.VECTOR ? R.string.search_scope : R.string.search_raster);
    }

    private void search() {
        String term=input.getText().toString().trim();
        if (term.isEmpty()) { input.setError("请输入地点名称"); return; }
        if (term.length()>160) { input.setError("请缩短搜索词"); return; }
        reset();
        int id=revision;
        host.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        status.setText("正在查找地点…");
        request=host.search.submit(term,origin,places -> {
            if (id!=revision || !dialog.isShowing() || host.isDestroyed()) return;
            render(places);
        });
    }

    private void render(List<PlaceSearch.Place> places) {
        if (places.isEmpty()) status.setText(R.string.search_empty);
        else status.setText(useLocation ? R.string.by_position : R.string.by_center);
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
            String detail=place.city ? (place.address.isEmpty() ? host.getString(R.string.city_point) :
                    host.getString(R.string.us_city_point,place.address)) : host.getString(R.string.map_point);
            TextView address=host.text(detail+" · "+place.point.label(),13,GRAY,false);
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
