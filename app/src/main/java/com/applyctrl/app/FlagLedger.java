package com.applyctrl.app;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Same UTF-8 ledger as Windows. Keep unflags to prevent stale copies restoring a flag. */
final class FlagLedger {
    static final String HEADER="ApplicationManagerFlags1";
    private final TreeMap<String,String> entries=new TreeMap<>();
    private static String key(String id){
        return Base64.encodeToString(id.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);
    }
    private static String id(String key){
        return new String(Base64.decode(key,Base64.NO_WRAP),StandardCharsets.UTF_8);
    }
    static FlagLedger load(String saved, Set<String> legacy){
        FlagLedger state=new FlagLedger();
        if(saved!=null) state.merge(saved);
        else for(String id: legacy) state.entries.put(key(id),"1000000000000 P 1");
        return state;
    }
    void set(String job,boolean on,long time){
        String k=key(job), old=entries.get(k);
        if(old!=null) time=Math.max(time,Long.parseLong(old.substring(0,13))+1);
        entries.put(k,time+" P "+(on?"1":"0"));
    }
    void merge(String text){
        String[] lines=text.replace("\r","").split("\n",-1);
        if(!HEADER.equals(lines[0]))throw new IllegalArgumentException();
        TreeMap<String,String> next=new TreeMap<>(entries);
        for(int i=1;i<lines.length;i++){
            String row=lines[i];
            if(row.isEmpty())continue;
            String[] parts=row.split(" ",-1);
            if(parts.length!=4||parts[0].isEmpty()||!key(id(parts[0])).equals(parts[0])
               ||!parts[1].matches("[0-9]{13}")||!parts[2].matches("[PW]")||!parts[3].matches("[01]"))
                throw new IllegalArgumentException();
            String value=row.substring(parts[0].length()+1), previous=next.get(parts[0]);
            if(previous==null||value.compareTo(previous)>0)next.put(parts[0],value);
        }
        entries.clear();entries.putAll(next);
    }
    Set<String> active(){
        Set<String> result=new HashSet<>();
        for(Map.Entry<String,String> entry:entries.entrySet())
            if(entry.getValue().endsWith(" 1")) result.add(id(entry.getKey()));
        return result;
    }
    String pack(){
        StringBuilder b=new StringBuilder(HEADER);
        for(Map.Entry<String,String> entry:entries.entrySet())
            b.append('\n').append(entry.getKey()).append(' ').append(entry.getValue());
        if(entries.isEmpty())b.append('\n');
        return b.toString();
    }
}
