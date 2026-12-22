using System;
using System.Text;
using System.Linq;
using System.IO;
using System.Collections.Generic;
partial class Manager {
 // Each line stores base64 job ID, Unix milliseconds, device and value.
 const string Header="ApplicationManagerFlags1";
 Dictionary<string,string> marks=new Dictionary<string,string>();
 static string Encode(string id){return Convert.ToBase64String(Encoding.UTF8.GetBytes(id));}
 static string Decode(string id){return Encoding.UTF8.GetString(Convert.FromBase64String(id));}
 static string Pack(Dictionary<string,string> map){return Header+"\n"+String.Join("\n",map.OrderBy(p=>p.Key,StringComparer.Ordinal).Select(p=>p.Key+" "+p.Value));}
 static Dictionary<string,string> Merge(string text,Dictionary<string,string> current){
  var rows=text.Replace("\r","").Split(new char[]{'\n'});if(rows[0]!=Header)throw new InvalidDataException();
  var map=new Dictionary<string,string>(current);
  foreach(string row in rows.Skip(1)){
   if(row=="")continue;string[] v=row.Split(new char[]{' '});long t;
   if(v.Length!=4||Decode(v[0]).Length==0||v[1].Length!=13||!long.TryParse(v[1],out t)||(v[2]!="P"&&v[2]!="W")||(v[3]!="0"&&v[3]!="1"))throw new InvalidDataException();
   string value=row.Substring(v[0].Length+1),old;
   if(!map.TryGetValue(v[0],out old)||String.CompareOrdinal(value,old)>0)map[v[0]]=value;
  }
  return map;
 }
 void ApplyMarks(){
  flags.Clear();foreach(var p in marks)if(p.Value.EndsWith("1"))flags.Add(Decode(p.Key));
 }
 void LoadMarks(){
  if(File.Exists(PathOf("marks.txt")))marks=Merge(File.ReadAllText(PathOf("marks.txt")),marks);
  else foreach(string id in flags)if(id.Length>0)marks[Encode(id)]="1000000000000 W 1";
  ApplyMarks();
 }
 void SyncFlags(){
  if(String.IsNullOrEmpty(source))throw new IOException();
  string path=Path.Combine(Folder,"Application-flags.txt");
  if(!File.Exists(path))throw new IOException();
  string remote=File.ReadAllText(path);
  var merged=Merge(remote,marks);var text=Pack(merged);var bytes=Encoding.UTF8.GetBytes(text);
  Save("marks.txt",bytes);marks=merged;ApplyMarks();
  if(remote.TrimEnd(new char[]{(char)10,(char)13})!=text.TrimEnd(new char[]{(char)10,(char)13})){
   if(File.ReadAllText(path)!=remote)throw new IOException();
   File.WriteAllBytes(path,bytes);
  }
 }
 void Toggle(){
  string id=Item.id,k=Encode(id);
  var next=new Dictionary<string,string>(marks);
  long t=DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
  if(next.ContainsKey(k))t=Math.Max(t,1+long.Parse(next[k].Substring(0,13)));
  next[k]=t+" W "+(flags.Contains(id)?"0":"1");
  try{Save("marks.txt",Encoding.UTF8.GetBytes(Pack(next)));marks=next;ApplyMarks();}
  catch{Warn("Could not save your flag.");return;}
  try{if(!local)SyncFlags();}catch{stamp.Text="Flags saved locally\nUse Update to sync";}
  Filter(id);
 }
}
