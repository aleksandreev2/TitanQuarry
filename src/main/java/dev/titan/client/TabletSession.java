package dev.titan.client;

import dev.titan.TabletLink.*;

/** The cursor follows a core UUID across snapshots, even if the list changes order. */
final class TabletSession {
    static final int ROWS=4;
    enum Mode { WATCH, RENAME, UNLINK }
    private View view;
    private int index;
    private Mode mode=Mode.WATCH;
    private String draft="";

    TabletSession(View view) { this.view=view; }
    View view() { return view; }
    int page() { return index/ROWS; }
    int pages() { return Math.max(1,(view.entries().size()+ROWS-1)/ROWS); }
    Entry selected() { return view.entries().isEmpty() ? null : view.entries().get(index); }
    Entry row(int row) {
        int i=page()*ROWS+row;
        return i<view.entries().size() ? view.entries().get(i) : null;
    }

    void update(View next) {
        Entry old=selected();
        boolean same=view.tablet().equals(next.tablet()) && view.hand()==next.hand();
        view=next;
        if(same && old!=null) {
            for(int i=0;i<next.entries().size();i++) {
                if(next.entries().get(i).id().equals(old.id())) {
                    index=i;
                    return;
                }
            }
        }
        // Never retarget an edit or a deletion to the next machine.
        cancel();
        index=same ? Math.max(0,Math.min(index,next.entries().size()-1)) : 0;
    }

    void turn(int delta) {
        int page=page()+delta;
        if(mode==Mode.WATCH && page>=0 && page<pages()) index=page*ROWS;
    }
    void select(int row) {
        if(mode==Mode.WATCH && row>=0 && row<ROWS && row(row)!=null) index=page()*ROWS+row;
    }

    Mode mode() { return mode; }
    String draft() { return draft; }
    void draft(String name) { draft=name; }
    void cancel() { mode=Mode.WATCH; draft=""; }
    void begin(Mode next) {
        if(selected()==null) return;
        mode=next;
        draft=next==Mode.RENAME ? selected().name() : "";
    }

    static boolean broken(Entry e) { return e.wearOn() && e.remaining()<=0; }
    boolean online() { return selected()!=null && selected().status()==Status.ONLINE; }
    Action power() {
        if(!online() || broken(selected())) return null;
        return selected().running() ? Action.PAUSE : Action.START;
    }
    Action fold() {
        if(!online()) return null;
        return selected().open() ? Action.FOLD : Action.OPEN;
    }
}
