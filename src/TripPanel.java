package app.threelocations;

import android.app.AlertDialog;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import static app.threelocations.MainActivity.*;

/** Screen-scoped travel mode, explicit consent and recommendation selection. */
final class TripPanel {
    interface Places { List<Trips.Venue> get(Geo center) throws IOException; }

    private final MainActivity host;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> pending;
    private int revision;
    private AlertDialog dialog;
    private Trips.Option route;
    private final TextView[] modes=new TextView[2];
    final DrivingTable routing=new DrivingTable();
    Places places;
    boolean driving;
    TextView query;

    TripPanel(MainActivity host) {
        this.host=host;
        places=center -> VenueFinder.nearby(host.map.tiles,center);
    }

    void controls(LinearLayout panel) {
        LinearLayout bar=host.stack(false);
        bar.setBackground(host.box(0xffedf3f1,13));
        bar.setPadding(dp(3),dp(3),dp(3),dp(3));
        for (int i=0;i<2;i++) {
            boolean car=i==1;
            TextView button=host.action(s(car ? R.string.car_mode : R.string.direct_mode),v -> {
                if (driving==car) return;
                cancel();
                resetSuggestions();
                driving=car;
                host.refresh();
            });
            modes[i]=button;
            bar.addView(button,new LinearLayout.LayoutParams(0,dp(44),1));
        }
        panel.addView(bar,-1,-2);
        LinearLayout info=host.stack(false);
        info.addView(host.hint,host.fill());
        query=host.action(s(R.string.query_drive),v -> confirm(false));
        info.addView(query);
        panel.addView(info,-1,-2);
    }

    private int dp(int n) { return host.dp(n); }
    private String s(int id,Object... args) { return host.getString(id,args); }

    private String length(double km) {
        return km<1 ? s(R.string.meters,Math.round(km*1000)) : s(R.string.kilometers,km);
    }

    private String leg(Trips.Leg value) {
        if (value==null) return s(R.string.unreachable);
        return driving ? s(R.string.road_leg,length(value.km),(long)Math.ceil(value.seconds/60))
                       : length(value.km);
    }

    void refresh() {
        for (int i=0;i<2;i++) {
            boolean selected=driving==(i==1);
            modes[i].setSelected(selected);
            modes[i].setBackground(host.box(selected ? GREEN : 0x00000000,11));
            modes[i].setTextColor(selected ? WHITE : GRAY);
        }
        Geo[] p=host.meeting.points;
        boolean ready=p[0]!=null && p[1]!=null && p[2]!=null;
        query.setVisibility(driving && ready ? View.VISIBLE : View.GONE);
        query.setText(route==null ? R.string.query_drive : R.string.update_drive);
        suggestionBar.setVisibility(current==null ? View.GONE : View.VISIBLE);
        if (current!=null) {
            details.setText(s(R.string.gap_caption,s(category(current.venue.kind)),Math.max(0,Math.ceil(current.gap*100-1e-8))));
            undo.setEnabled(!history.isEmpty());
        }
        if (!driving) return;
        int active=host.meeting.active;
        if (active>=0) host.hint.setText(s(R.string.drive_pick,ROLES[active]));
        else host.hint.setText(route==null ? R.string.drive_ready : R.string.drive_estimate);
        for (int i=0;i<2;i++)
            host.distances[i].setText(route==null ? "—" : leg(i==0 ? route.a : route.b));
    }

    void changed() {
        cancel();
        route=null;
        resetSuggestions();
    }

    void cancel() {
        revision++;
        if (pending!=null) pending.cancel(true);
        pending=null;
        if (dialog!=null) dialog.dismiss();
        dialog=null;
    }

    void close() {
        cancel();
        worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
    }

    void confirm(boolean recommend) {
        Geo[] p=host.meeting.points;
        if (p[0]==null || p[1]==null || (!recommend && p[2]==null)) {
            host.tip(s(R.string.choose_starts));
            return;
        }
        if (recommend && Trips.middle(p[0],p[1])==null) {
            host.tip(s(R.string.no_center));
            return;
        }
        host.locator.stop();
        cancel();
        int id=revision;
        int explanation=recommend ? (driving ? R.string.car_consent : R.string.direct_consent)
                                  : R.string.drive_consent;
        dialog=new AlertDialog.Builder(host)
            .setTitle(recommend ? R.string.suggest_title : R.string.query_drive)
            .setMessage(explanation).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.continue_trip,(d,w) -> {
                if (id==revision) start(recommend);
            }).show();
    }

    private void start(boolean recommend) {
        int id=++revision;
        boolean car=driving;
        Geo[] points=host.meeting.points.clone();
        dialog=new AlertDialog.Builder(host).setMessage(recommend ? R.string.finding : R.string.routing)
            .setNegativeButton(android.R.string.cancel,(d,w) -> cancel())
            .setOnCancelListener(d -> cancel()).show();
        pending=worker.submit(() -> {
            try {
                List<Trips.Option> options;
                if (recommend) {
                    Geo a=points[0],b=points[1];
                    options=Trips.shortlist(a,b,places.get(Trips.middle(a,b)));
                    if (options.isEmpty()) { failed(id,R.string.no_venues); return; }
                    if (car) {
                        List<Trips.Venue> venues=new ArrayList<>();
                        for (Trips.Option o:options) venues.add(o.venue);
                        options=Trips.rank(a,b,routing.query(a,b,venues),true);
                        if (options.isEmpty()) { failed(id,R.string.no_paired_route); return; }
                    }
                } else {
                    Trips.Venue c=new Trips.Venue("","",points[2]);
                    options=routing.query(points[0],points[1],Collections.singletonList(c));
                }
                List<Trips.Option> result=options;
                ui.post(() -> {
                    if (!finish(id)) return;
                    if (recommend) offer(result);
                    else { route=result.get(0); host.refresh(); }
                });
            } catch (IOException e) {
                failed(id,R.string.trip_error);
            }
        });
    }

    private boolean finish(int id) {
        if (id!=revision || host.isFinishing() || host.isDestroyed()) return false;
        pending=null;
        if (dialog!=null) dialog.dismiss();
        dialog=null;
        return true;
    }

    private void failed(int id,int message) {
        ui.post(() -> {
            if (finish(id)) dialog=new AlertDialog.Builder(host).setMessage(message)
                .setPositiveButton(android.R.string.ok,null).show();
        });
    }

    private final List<Trips.Option> pool=new ArrayList<>(), deck=new ArrayList<>();
    private final Deque<Selection> history=new ArrayDeque<>();
    private Trips.Option current;
    private LinearLayout suggestionBar;
    TextView details,undo;

    private final class Selection {
        final Geo point=host.meeting.points[2];
        final String name=host.names[2];
        final int active=host.meeting.active;
        final Trips.Option chosen=current, trip=route;
        final double x=host.map.cx,y=host.map.cy,zoom=host.map.zoom;
    }

    void recommendationBar(LinearLayout panel) {
        suggestionBar=host.stack(false);
        details=host.action("",v -> explain());
        details.setTextSize(13);
        details.setGravity(Gravity.CENTER_VERTICAL);
        details.setSingleLine(true);
        details.setEllipsize(android.text.TextUtils.TruncateAt.END);
        suggestionBar.addView(details,host.fill());
        undo=host.action(s(R.string.undo),v -> undo());
        suggestionBar.addView(undo);
        panel.addView(suggestionBar,-1,-2);
    }

    private void resetSuggestions() {
        current=null;
        pool.clear();
        deck.clear();
        history.clear();
    }

    private void offer(List<Trips.Option> options) {
        if (!options.get(0).inRange()) {
            int id=revision;
            dialog=new AlertDialog.Builder(host).setMessage(R.string.outside)
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(R.string.allow_alternative,(d,w) -> {
                    if (revision==id) fillPool(options,3);
                }).show();
        } else fillPool(options,6);
    }

    private void fillPool(List<Trips.Option> options,int limit) {
        resetSuggestions();
        for (Trips.Option item:options) {
            if (item.inRange()!=options.get(0).inRange() || pool.size()==limit) break;
            pool.add(item);
        }
        shuffle();
    }

    void shuffle() {
        if (pool.isEmpty()) { confirm(true); return; }
        host.locator.stop();
        if (deck.isEmpty()) deck.addAll(pool);
        Geo old=host.meeting.points[2];
        List<Trips.Option> choices=new ArrayList<>(deck);
        if (old!=null) choices.removeIf(o -> o.venue.point.km(old)<.001);
        if (choices.isEmpty()) {
            deck.clear();
            for (Trips.Option o:pool) if (o.venue.point.km(old)>=.001) choices.add(o);
            if (choices.isEmpty()) { host.tip(s(R.string.only_one)); return; }
            deck.addAll(choices);
        }
        // Lead with the highest-scoring match, then shuffle the remaining pool.
        if (current!=null || !history.isEmpty()) Collections.shuffle(choices);
        history.push(new Selection());
        if (history.size()>20) history.removeLast();
        current=choices.get(0);
        deck.remove(current);
        host.names[2]=current.venue.name;
        host.meeting.put(2,current.venue.point);
        route=driving ? current : null;
        host.refresh();
        host.map.fit();
    }

    private void undo() {
        if (history.isEmpty()) return;
        host.locator.stop();
        Selection before=history.pop();
        if (!deck.contains(current)) deck.add(current);
        current=before.chosen;
        deck.remove(current);
        route=before.trip;
        host.meeting.points[2]=before.point;
        host.meeting.active=before.active;
        host.names[2]=before.name;
        host.map.zoom=Math.min(before.zoom,host.map.tiles.mode()==Tiles.VECTOR ? 22 : 19);
        host.map.move(before.x,before.y);
        host.refresh();
    }

    private void explain() {
        if (current==null) return;
        String message=s(current.inRange() ? R.string.in_range : R.string.alternatives,pool.size())
                +"\n"+s(driving ? R.string.car_rule : R.string.line_rule)+"\n\n"
                +s(R.string.leg_a,leg(current.a))+"\n"+s(R.string.leg_b,leg(current.b))+"\n\n"
                +s(driving ? R.string.car_credit : R.string.line_credit);
        dialog=new AlertDialog.Builder(host).setTitle(current.venue.name).setMessage(message)
            .setPositiveButton(android.R.string.ok,null).show();
    }

    private static int category(String kind) {
        switch (kind) {
            case "cinema": return R.string.cinema;
            case "karaoke": case "karaoke_box": return R.string.karaoke;
            case "bowling": case "bowling_alley": return R.string.bowling;
            case "theatre": case "music_venue": return R.string.theatre;
            case "museum": case "arts_centre": return R.string.arts;
            case "escape_game": return R.string.escape;
            case "amusement_arcade": return R.string.arcade;
            default: return R.string.leisure;
        }
    }
}
