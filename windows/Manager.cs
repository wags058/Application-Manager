using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Drawing;
using System.Windows.Forms;
using System.Diagnostics;
using System.Reflection;
using System.Runtime.Serialization.Json;
using System.Text;

#pragma warning disable 0649
public class Record {
 public string id,category,company,title,location,hours,pay,timing,status,summary,requirements,notes,url,source,linkLabel,format,priority,verification,appliedDate,referral;
 public override string ToString(){return (company+" "+title+" "+location+" "+status+" "+summary+" "+notes+" "+requirements+" "+format);}
}
public class Folders {public string resumes,coverLetters;}
public class Data {
 public int schemaVersion;
 public string updatedAt;
 public Record[] jobs,documents;
 public Folders folders;
 public static bool Safe(string s){Uri u;return Uri.TryCreate(s,UriKind.Absolute,out u)&&u.Scheme=="https"&&u.Host!=""&&u.UserInfo=="";}
 public static Data Parse(byte[] bytes){
  if(bytes.Length>5242880)throw new InvalidDataException();
  Data d=(Data)new DataContractJsonSerializer(typeof(Data)).ReadObject(new MemoryStream(bytes));
  if(d==null||d.schemaVersion!=1||d.jobs==null||d.documents==null||d.jobs.Length>2000||d.documents.Length>500)throw new InvalidDataException();
  if(d.folders==null)d.folders=new Folders();
  if((!String.IsNullOrEmpty(d.folders.resumes)&&!Safe(d.folders.resumes))||(!String.IsNullOrEmpty(d.folders.coverLetters)&&!Safe(d.folders.coverLetters)))throw new InvalidDataException();
  var ids=new HashSet<string>();
  foreach(var r in d.jobs.Concat(d.documents)){
   bool job=d.jobs.Contains(r);
   if(r==null||String.IsNullOrWhiteSpace(r.id)||!ids.Add(r.id)||String.IsNullOrWhiteSpace(r.title)||
    (job? (r.category!="applied"&&r.category!="potential")||String.IsNullOrWhiteSpace(r.company)||String.IsNullOrWhiteSpace(r.status)||
    (!String.IsNullOrEmpty(r.url)&&!Safe(r.url)) : (r.category!="resumes"&&r.category!="coverLetters")||!Safe(r.url)))throw new InvalidDataException();
  }
  return d;
 }
 public static Data BuiltIn(){using(var s=Assembly.GetExecutingAssembly().GetManifestResourceStream("records"))using(var m=new MemoryStream()){s.CopyTo(m);return Parse(m.ToArray());}}
}
partial class Manager:Form {
 static readonly Color Ink=Color.FromArgb(19,43,45),Dark=Color.FromArgb(18,59,60),Teal=Color.FromArgb(20,97,92),Muted=Color.FromArgb(82,107,103),Pale=Color.FromArgb(228,241,237),Bg=Color.FromArgb(242,245,243),Red=Color.FromArgb(158,56,56);
 readonly string[] keys={"resumes","coverLetters","applied","potential"}, names={"Resumes","Cover Letters","Jobs Applied For","Potential Jobs"};
 readonly string dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"ApplicationManagerPC");
 readonly HashSet<string> flags=new HashSet<string>();
 readonly Button[] nav=new Button[4];
 readonly Font bold=new Font("Segoe UI",11,FontStyle.Bold),small=new Font("Segoe UI",10);
 readonly ListBox list=new ListBox();
 readonly TextBox search=new TextBox();
 readonly Panel details=new Panel();
 readonly Label heading=new Label(),stamp=new Label(),total=new Label();
 readonly Button open=new Button(),other=new Button(),flag=new Button();
 Data data;
 int page=2;
 string source="";
 IEnumerable<Record> All {get{return data.documents.Concat(data.jobs);}}
 Record Item {get{return list.SelectedItem as Record;}}
 string PathOf(string file){return Path.Combine(dir,file);}
 void Save(string name,byte[] bytes){
  string dest=PathOf(name),tmp=dest+".new";
  File.WriteAllBytes(tmp,bytes);
  if(File.Exists(dest))File.Replace(tmp,dest,null);else File.Move(tmp,dest);
 }
 void Warn(string s){MessageBox.Show(this,s,"Application Manager",MessageBoxButtons.OK,MessageBoxIcon.Information);}
 void Launch(string s){
  if(!Data.Safe(s))return;
  try{Process.Start(new ProcessStartInfo(new Uri(s).AbsoluteUri){UseShellExecute=true});}catch{Warn("Windows could not open this link.");}
 }
 T Place<T>(Control parent,T c,int x,int y,int w,int h,AnchorStyles anchors=AnchorStyles.Top|AnchorStyles.Left) where T:Control{
  c.SetBounds(x,y,w,h);c.Anchor=anchors;parent.Controls.Add(c);return c;
 }
 Label LabelAt(Control p,string text,int x,int y,int w,int h,Font f,Color color){
  return Place(p,new Label{Text=text,Font=f,ForeColor=color,UseMnemonic=false,TextAlign=ContentAlignment.MiddleLeft},x,y,w,h);
 }
 Button Style(Button b,string s,Color bg,Color fg,Action action){
  b.Text=s;b.BackColor=bg;b.ForeColor=fg;b.FlatStyle=FlatStyle.Flat;b.FlatAppearance.BorderSize=0;b.Cursor=Cursors.Hand;b.Font=bold;
  b.Click+=(o,e)=>action();return b;
 }
 const AnchorStyles Across=AnchorStyles.Left|AnchorStyles.Top|AnchorStyles.Right, Tall=AnchorStyles.Top|AnchorStyles.Bottom|AnchorStyles.Left, Foot=AnchorStyles.Left|AnchorStyles.Bottom;
 public Manager(){
  Text="Application Manager   |   Windows 2.5";StartPosition=FormStartPosition.CenterScreen;BackColor=Bg;ForeColor=Ink;Font=small;
  AutoScaleMode=AutoScaleMode.None;ClientSize=new Size(1160,720);MinimumSize=new Size(1060,610);
  Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
  data=Data.BuiltIn();
  try{
   Directory.CreateDirectory(dir);
   if(File.Exists(PathOf("cache.json")))data=Data.Parse(File.ReadAllBytes(PathOf("cache.json")));
   if(File.Exists(PathOf("source.txt")))source=File.ReadAllText(PathOf("source.txt"));
   if(File.Exists(PathOf("flags.txt")))flags.UnionWith(File.ReadAllLines(PathOf("flags.txt")));
   LoadMarks();
  }catch{Warn("Some local settings could not be read. Check your records and use Update if needed.");}
  var rail=Place(this,new Panel{BackColor=Dark},0,0,248,720,Tall);
  LabelAt(rail,"Application\nManager",24,20,215,84,new Font("Segoe UI",21,FontStyle.Bold),Color.White);
  LabelAt(rail,"DOCUMENTS",24,134,200,24,small,Color.FromArgb(163,202,193));
  LabelAt(rail,"JOB SEARCH",24,292,200,24,small,Color.FromArgb(163,202,193));
  for(int i=0;i<4;i++){
   int k=i;
   nav[i]=Place(rail,Style(new Button(),"",Dark,Color.White,()=>Switch(k)),12,162+(i%2)*52+(i/2)*158,224,48);
   nav[i].TextAlign=ContentAlignment.MiddleLeft;
  }
  Place(rail,Style(new Button(),"Choose data file",Dark,Color.White,()=>RefreshAll(true)),22,515,204,43,Foot);
  Place(rail,Style(new Button(),"Update",Pale,Dark,()=>RefreshAll(false)),22,563,204,43,Foot);
  Place(rail,stamp,24,625,212,74,Foot);stamp.ForeColor=Pale;
  Place(this,heading,274,18,430,52);heading.Font=new Font("Segoe UI",21,FontStyle.Bold);
  Place(this,total,734,25,398,40,AnchorStyles.Top|AnchorStyles.Right);total.TextAlign=ContentAlignment.MiddleRight;total.ForeColor=Muted;
  LabelAt(this,"Search",279,81,70,32,bold,Muted);
  Place(this,search,354,83,694,30,Across);search.Font=new Font("Segoe UI",12);search.AccessibleName="Search this section";
  Place(this,Style(new Button(),"Clear",Pale,Teal,()=>search.Clear()),1059,80,76,34,AnchorStyles.Top|AnchorStyles.Right);
  list.BorderStyle=BorderStyle.None;list.DrawMode=DrawMode.OwnerDrawFixed;list.ItemHeight=86;list.IntegralHeight=false;list.DrawItem+=DrawRow;
  Place(this,list,278,134,352,560,Tall);
  var card=Place(this,new Panel{BackColor=Color.White},646,134,489,560,Across|AnchorStyles.Bottom);
  details.AutoScroll=true;Place(card,details,0,0,489,485,Across|AnchorStyles.Bottom);
  Place(card,Style(open,"Open",Teal,Color.White,()=>{OpenItem();}),12,502,153,42,Foot);
  Place(card,Style(other,"Reference",Pale,Teal,()=>Launch(page<2?(page==0?data.folders.resumes:data.folders.coverLetters):Item.source)),171,502,118,42,Foot);
  Place(card,Style(flag,"Flag",Bg,Red,Toggle),295,502,80,42,Foot);
  list.DoubleClick+=(o,e)=>{if(IsResume(Item))OpenItem();};
  list.SelectedIndexChanged+=(o,e)=>ShowDetails();
  search.TextChanged+=(o,e)=>Filter(null);
  details.SizeChanged+=(o,e)=>{if(IsHandleCreated&&!Disposing)ShowDetails();};
  KeyPreview=true;KeyDown+=(o,e)=>{if(e.Control&&e.KeyCode==Keys.F){search.Focus();search.SelectAll();e.SuppressKeyPress=true;}if(e.KeyCode==Keys.Escape)search.Clear();};
  Switch(page);
  Shown+=(o,e)=>{try{Connect();data=Data.Parse(File.ReadAllBytes(source));if(!local)try{SyncFlags();}catch{}Switch(page);}catch{stamp.Text="Using saved data";}};
 }
 void Switch(int k){
  page=k;heading.Text=names[k];stamp.Text=(local?"Local starter":"Linked data file")+(String.IsNullOrWhiteSpace(data.updatedAt)?"":"  /  Updated\n"+data.updatedAt);
  for(int i=0;i<4;i++){
   nav[i].Text="  "+names[i]+"   "+All.Count(r=>r.category==keys[i]);
   nav[i].BackColor=i==k?Teal:Dark;
  }
  search.Clear();Filter(null);
 }
 void Filter(string keep){
  var items=All.Where(r=>r.category==keys[page]&&r.ToString().IndexOf(search.Text.Trim(),StringComparison.OrdinalIgnoreCase)>=0).OrderByDescending(r=>page==3&&flags.Contains(r.id)).ToArray();
  list.BeginUpdate();list.Items.Clear();list.Items.AddRange(items);
  if(items.Length>0)list.SelectedIndex=Math.Max(0,Array.FindIndex(items,r=>r.id==keep));
  list.EndUpdate();total.Text=items.Length+(items.Length==1?" result":" results");ShowDetails();
 }
 void DrawRow(object sender,DrawItemEventArgs e){
  if(e.Index<0||e.Index>=list.Items.Count)return;
  Record r=(Record)list.Items[e.Index];Rectangle a=e.Bounds;
  bool selected=(e.State&DrawItemState.Selected)!=0,marked=page==3&&flags.Contains(r.id);
  using(var b=new SolidBrush(marked?Color.FromArgb(255,241,241):selected?Pale:Color.White))e.Graphics.FillRectangle(b,a);
  if(selected)using(var b=new SolidBrush(Teal))e.Graphics.FillRectangle(b,a.Left,a.Top,5,a.Height);
  var opts=TextFormatFlags.NoPrefix|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine;
  TextRenderer.DrawText(e.Graphics,(marked?"FLAGGED   /   ":"")+(r.company??r.format),small,new Rectangle(a.Left+15,a.Top+8,a.Width-26,21),marked?Red:Teal,opts);
  TextRenderer.DrawText(e.Graphics,r.title,bold,new Rectangle(a.Left+15,a.Top+30,a.Width-26,24),Ink,opts);
  TextRenderer.DrawText(e.Graphics,r.status??"Open document",small,new Rectangle(a.Left+15,a.Top+56,a.Width-26,23),Muted,opts);
  e.Graphics.DrawLine(Pens.Gainsboro,a.Left,a.Bottom-1,a.Right,a.Bottom-1);
 }
 readonly Font titleFont=new Font("Segoe UI",16,FontStyle.Bold);
 int y;
 void Line(string s,Font f,Color color,int gap){
  if(String.IsNullOrWhiteSpace(s))return;
  int w=Math.Max(200,details.Width-65);
  int h=TextRenderer.MeasureText(s,f,new Size(w-5,0),TextFormatFlags.WordBreak|TextFormatFlags.NoPrefix).Height+6;
  LabelAt(details,s,22,y,w,h,f,color);y+=h+gap;
 }
 void Field(string label,string s){
  if(String.IsNullOrWhiteSpace(s))return;
  Line(label,bold,Teal,0);Line(s,small,Ink,12);
 }
 void ShowDetails(){
  details.SuspendLayout();details.AutoScrollPosition=Point.Empty;
  while(details.Controls.Count>0)details.Controls[0].Dispose();
  y=20;Record r=Item;
  open.Visible=r!=null&&Data.Safe(r.url);open.Text=IsResume(r)?"View résumé":page<2?"Open document":"Open job posting";
  other.Text=page<2?"Document folder":"Reference";
  other.Visible=page<2?Data.Safe(page==0?data.folders.resumes:data.folders.coverLetters):(r!=null&&Data.Safe(r.source)&&r.source!=r.url);
  flag.Visible=page==3&&r!=null;
  if(r==null){
   Line(search.Text.Length>0?"No matches":"No "+names[page].ToLower()+" yet",titleFont,Ink,6);
   Line(search.Text.Length>0?"Try another search.":page<2?"Choose a data file to browse your documents.":"Update your data to see new jobs.",small,Muted,0);
  }else{
   flag.Text=flags.Contains(r.id)?"Unflag":"Flag";
   Line(r.company??r.format,bold,Teal,3);Line(r.title,titleFont,Ink,6);
   Line(r.status,bold,Muted,3);Line(r.location,small,Muted,14);
   Field("Applied",r.appliedDate);Field("Summary",r.summary);Field("Schedule",r.hours);Field("Pay",r.pay);Field("Timing",r.timing);
   Field("Requirements",r.requirements);Field("Notes",r.notes);Field("Referral",r.referral);Field("Priority",r.priority);Field("Verification",r.verification);
  }
  details.ResumeLayout(true);
 }
 [STAThread] static void Main(){
  Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);
  if(!Next())Application.Run(new Manager());
 }
}