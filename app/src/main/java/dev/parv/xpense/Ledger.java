package dev.parv.xpense;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static dev.parv.xpense.Book.*;

/** All writes, including background capture, pass through one serial executor.
 * SQLite's rollback journal protects both normal edits and bulk replacement. */
final class Ledger extends SQLiteOpenHelper {
    static final ExecutorService io=Executors.newSingleThreadExecutor();
    static final Handler main=new Handler(Looper.getMainLooper());
    private static Ledger instance;
    static synchronized Ledger get(Context c){
        if(instance==null)instance=new Ledger(c.getApplicationContext());
        return instance;
    }
    final android.app.Application context;
    final SharedPreferences settings;
    volatile Book snapshot;
    volatile Runnable changed;
    Ledger(Context c){
        super(c,"xpense.db",null,1,db->{throw new SQLiteException("Database requires recovery");});
        context=(android.app.Application)c.getApplicationContext();settings=c.getSharedPreferences("device",0);
    }
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE ledger (id TEXT PRIMARY KEY, data BLOB NOT NULL)");
        db.execSQL("CREATE TABLE previous (id TEXT PRIMARY KEY, data BLOB NOT NULL)");
        try{write(db,new Book(),Book.fresh(LocalDate.now()));}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    public void onUpgrade(SQLiteDatabase db,int from,int to) {
        // A future version must provide an explicit, transactional migration.
        throw new SQLiteException("Unsupported upgrade. Database preserved.");
    }
    private Book read(String table)throws IOException{
        Book b=new Book();
        try(Cursor c=getReadableDatabase().query(table,new String[]{"id","data"},null,null,null,null,"rowid")){
            while(c.moveToNext()){
                Row r=Vault.decode(c.getBlob(1));valid(c.getString(0).equals(r.id()));b.put(r);
            }
        }
        b.validate();return b;
    }
    Book current()throws IOException{
        if(snapshot==null)snapshot=read("ledger");
        return snapshot;
    }
    private void write(SQLiteDatabase db,Book old,Book next)throws IOException{
        for(String key:old.rows.keySet())if(!next.rows.containsKey(key))
            db.delete("ledger","id=?",new String[]{key});
        for(Row r:next.rows.values())if(old.rows.get(r.id())!=r) {
            ContentValues values=new ContentValues();
            values.put("id",r.id());values.put("data",Vault.encode(r));
            if(db.replaceOrThrow("ledger",null,values)==-1)throw new IOException("Write failed");
        }
    }
    void edit(Consumer<Book> action)throws IOException{
        Book b=new Book(current());action.accept(b);commit(b,false);
    }
    void restorePrevious()throws IOException {commit(read("previous"),true);}
    void commit(Book b,boolean replace)throws IOException{
        Book old=current();b.validate();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            if(replace){
                db.execSQL("DELETE FROM previous");
                db.execSQL("INSERT INTO previous SELECT * FROM ledger");
                db.execSQL("DELETE FROM ledger");
            }
            write(db,replace?new Book():old,b);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        snapshot=b;
        main.post(()->{if(changed!=null)changed.run();});
    }
    boolean enabled(String name){return settings.getBoolean(name,!name.equals("capture")&&!name.equals("lock"));}
    boolean locked(){return enabled("lock");}
}
