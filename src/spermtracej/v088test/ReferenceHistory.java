package spermtracej.v088test;

import java.io.IOException;
import java.util.*;
import static spermtracej.v088test.PortableProjects.t;

/** Window-local history. Each save adds just one immutable revision. */
final class ReferenceHistory {
    final ReferenceStore store;
    private final Deque<Change> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private static final class Change {
        final ReferenceStore.Revision source, saved, previousSelection;
        Change(ReferenceStore.Revision source,ReferenceStore.Revision saved,ReferenceStore.Revision selection){
            this.source=copy(source);this.saved=copy(saved);this.previousSelection=copy(selection);
        }
        private static ReferenceStore.Revision copy(ReferenceStore.Revision r){
            return r==null?null:new ReferenceStore.Revision(r.id,r.version,(Properties)r.data.clone());
        }
    }
    ReferenceHistory(ReferenceStore store){this.store=store;}
    boolean canUndo(){return !past.isEmpty();}
    boolean canRedo(){return !future.isEmpty();}
    ReferenceStore.Revision save(ReferenceStore.Revision source,boolean duplicate,Properties p,ReferenceStore.Revision selection)throws IOException{
        ReferenceStore.Revision r=store.save(source,duplicate,p);
        past.push(new Change(source,r,selection));future.clear();return r;
    }
    ReferenceStore.Revision undo()throws IOException{
        Change change=past.element();store.remove(change.saved);
        future.push(past.pop());return change.previousSelection;
    }
    ReferenceStore.Revision redo()throws IOException{
        Change change=future.element();
        store.locked(()->{
            if(change.source!=null)store.requireCurrent(change.source);
            for(ReferenceStore.Revision r:store.all())
                if(r.id.equals(change.saved.id)&&r.version>=change.saved.version)
                    throw new IOException(t("O histórico divergiu da biblioteca.","History conflicts with the library."));
            store.writeNew(change.saved);return null;
        });
        past.push(future.pop());return change.saved;
    }
    void delete(ReferenceStore.Revision r)throws IOException{
        store.remove(r);past.clear();future.clear();
    }
}
