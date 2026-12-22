using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Windows.Forms;
[assembly: AssemblyVersion("2.5.0.0")]
partial class Manager {
 const int Build=7;
 static string UpdateKey(){
  using(var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("update-key")){
   if(stream==null)return "";
   using(var reader=new StreamReader(stream))return reader.ReadToEnd().Trim();
  }
 }
 string Folder {get{return Path.GetDirectoryName(source);}}
 static string Detect(){
  foreach(var drive in DriveInfo.GetDrives()){
   if(drive.DriveType==DriveType.CDRom||drive.DriveType==DriveType.Removable)continue;
   string f=Path.Combine(drive.Name,"My Drive","Application Manager","job-search-data.json");
   if(File.Exists(f))return f;
  }
  return "";
 }
 Form Preview(Record doc){
  var view=new Form{Text=doc.title,StartPosition=FormStartPosition.CenterParent,BackColor=Bg,MinimumSize=new Size(540,480),
   ClientSize=new Size(Math.Min(930,Screen.FromControl(this).WorkingArea.Width-80),Math.Min(970,Screen.FromControl(this).WorkingArea.Height-95))};
  var bar=new Panel{Dock=DockStyle.Top,Height=64,BackColor=Dark};
  var scroll=new Panel{Dock=DockStyle.Fill,AutoScroll=true};
  view.Controls.Add(scroll);view.Controls.Add(bar);
  var pageImage=new PictureBox{SizeMode=PictureBoxSizeMode.Zoom,BackColor=Color.White};
  scroll.Controls.Add(pageImage);
  byte[] pixels=File.ReadAllBytes(Path.Combine(Folder,"Resume-preview.png"));
  using(var m=new MemoryStream(pixels))
  using(var img=Image.FromStream(m))pageImage.Image=new Bitmap(img);
  view.FormClosed+=(o,e)=>pageImage.Image.Dispose();
  int zoom=100;
  Action layout=()=>{
   int width=(scroll.Width-48)*zoom/100;
   scroll.AutoScrollPosition=Point.Empty;
   pageImage.SetBounds(Math.Max(12,(scroll.Width-width-18)/2),12,width,(int)((double)width*pageImage.Image.Height/pageImage.Image.Width));
  };
  scroll.Resize+=(o,e)=>layout();view.Shown+=(o,e)=>layout();
  LabelAt(bar,"Résumé  /  Saved preview",20,9,225,44,bold,Color.White);
  Place(bar,Style(new Button(),"−",Teal,Color.White,()=>{zoom=Math.Max(60,zoom-20);layout();}),246,11,42,41);
  Place(bar,Style(new Button(),"+",Teal,Color.White,()=>{zoom=Math.Min(240,zoom+20);layout();}),294,11,42,41);
  Place(bar,Style(new Button(),"Edit",Pale,Dark,()=>Launch(doc.url)),bar.Width-118,11,100,41,AnchorStyles.Right|AnchorStyles.Top);
  return view;
 }
 bool IsResume(Record r){return r!=null&&r.category=="resumes"&&data.documents.Count(x=>x.category=="resumes")==1&&!String.IsNullOrEmpty(source)&&File.Exists(Path.Combine(Folder,"Resume-preview.png"));}
 void OpenItem(){
  if(Item==null)return;
  if(IsResume(Item)){try{using(var v=Preview(Item))v.ShowDialog(this);}catch{Warn("Preview unavailable. Try Update.");}}
  else Launch(Item.url);
 }
 static byte[] Verify(byte[] pkg,out int version){
  if(pkg.Length<390||pkg.Length>32*1024*1024)throw new InvalidDataException();
  string key=UpdateKey();if(String.IsNullOrEmpty(key))throw new InvalidDataException("No release key configured for this build.");
  byte[] sig=pkg.Take(384).ToArray(),body=pkg.Skip(384).ToArray();
  using(var rsa=RSA.Create()){
   rsa.ImportParameters(new RSAParameters{Modulus=Convert.FromBase64String(key),Exponent=new byte[]{1,0,1}});
   if(!rsa.VerifyData(body,sig,HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1))throw new InvalidDataException("Invalid release signature");
  }
  version=BitConverter.ToInt32(body,0);
  if(body[4]!=77||body[5]!=90)throw new InvalidDataException();
  return body.Skip(4).ToArray();
 }
 static bool StartNew(string folder,byte[] pkg){
  int version;var exe=Verify(pkg,out version);if(version<=Build)return false;
  string dest=Path.Combine(folder,"ApplicationManager-"+version+".exe");
  if(!File.Exists(dest)||!File.ReadAllBytes(dest).SequenceEqual(exe))File.WriteAllBytes(dest,exe);
  Process.Start(new ProcessStartInfo(dest){UseShellExecute=false,WorkingDirectory=folder});return true;
 }
 static bool Next(){
  string dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"ApplicationManagerPC");
  try{string path=Path.Combine(dir,"release.bin");return File.Exists(path)&&StartNew(dir,File.ReadAllBytes(path));}catch{return false;}
 }
 bool local=true;
 void Connect(){
  string offline=Path.Combine(PathOf("Offline"),"job-search-data.json");
  string path=(!String.IsNullOrEmpty(source)&&File.Exists(source)&&!String.Equals(source,offline,StringComparison.OrdinalIgnoreCase))?source:"";
  if(String.IsNullOrEmpty(path))try{path=Detect();}catch{}
  if(String.IsNullOrEmpty(path)&&!String.IsNullOrEmpty(source)&&!String.Equals(source,offline,StringComparison.OrdinalIgnoreCase))throw new IOException("The linked job data file is unavailable.");
  local=String.IsNullOrEmpty(path);
  if(local){
   string store=PathOf("Offline");
   Directory.CreateDirectory(store);
   path=Path.Combine(store,"job-search-data.json");
   if(!File.Exists(path)){
    using(var input=Assembly.GetExecutingAssembly().GetManifestResourceStream("records"))
    using(var file=File.Create(path))input.CopyTo(file);
   }
  }
  Data.Parse(File.ReadAllBytes(path));
  Save("source.txt",Encoding.UTF8.GetBytes(path));source=path;
 }
 void RefreshAll(bool choose){
  if(choose){
   using(var picker=new OpenFileDialog{Title="Select job-search-data.json",Filter="JSON files (*.json)|*.json",CheckFileExists=true}){
    if(picker.ShowDialog(this)!=DialogResult.OK)return;
    try{Data.Parse(File.ReadAllBytes(picker.FileName));source=picker.FileName;}catch{Warn("Invalid job data file.");return;}
   }
  }
  try{Connect();}catch{Warn("Data unavailable. Your saved records are still available.");return;}
  Cursor=Cursors.WaitCursor;
  var report=new List<string>();
  try{
   string release=Path.Combine(Folder,"Windows.amupdate");
   if(File.Exists(release)&&String.IsNullOrEmpty(UpdateKey()))report.Add("Signed software updates are not configured for this build.");
   else if(File.Exists(release)){
    var pkg=File.ReadAllBytes(release);int version;Verify(pkg,out version);
    if(version>Build){Save("release.bin",pkg);if(StartNew(dir,pkg)){Close();return;}}
    report.Add(local?"Local update package checked.":"Windows app is current.");
   }else if(!local)report.Add("No Windows update package found.");
  }catch{report.Add("Windows update failed verification or installation.");}
  try{
   var bytes=File.ReadAllBytes(source);var next=Data.Parse(bytes);
   Save("cache.json",bytes);data=next;report.Add(data.jobs.Length+" jobs loaded.");
  }catch{report.Add("Jobs unavailable. Kept the previous data.");}
  if(local)report.Add("Using local records. No shared job data file is linked.");else try{SyncFlags();report.Add("Flags merged with the shared data folder.");}catch{report.Add("Flag sync unavailable. Local flags retained.");}
  Switch(page);Cursor=Cursors.Default;Warn(String.Join("\n",report));
 }
}
