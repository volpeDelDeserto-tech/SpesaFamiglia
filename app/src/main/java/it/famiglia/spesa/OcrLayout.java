package it.famiglia.spesa;
import java.util.*;
/** Reassembles receipt rows using image coordinates instead of ML Kit block order. */
public final class OcrLayout {
 public static final class Fragment {
  public final String text; public final int left,top,right,bottom;
  public Fragment(String text,int left,int top,int right,int bottom){this.text=text;this.left=left;this.top=top;this.right=right;this.bottom=bottom;}
  double center(){return (top+bottom)/2.0;} int height(){return Math.max(1,bottom-top);}
 }
 public static String reconstruct(List<Fragment> input){
  List<Fragment> sorted=new ArrayList<>(input);sorted.sort(Comparator.comparingDouble(Fragment::center).thenComparingInt(f->f.left));
  List<List<Fragment>> rows=new ArrayList<>();
  for(Fragment f:sorted){List<Fragment> match=null;double best=Double.MAX_VALUE;
   for(int i=rows.size()-1;i>=Math.max(0,rows.size()-3);i--){List<Fragment> row=rows.get(i);double cy=0,h=0;boolean overlapsX=false;for(Fragment a:row){cy+=a.center();h+=a.height();if(Math.min(a.right,f.right)>Math.max(a.left,f.left))overlapsX=true;}cy/=row.size();h/=row.size();double delta=Math.abs(cy-f.center());if(!overlapsX&&delta<=Math.min(h,f.height())*.6&&delta<best){best=delta;match=row;}}
   if(match==null){match=new ArrayList<>();rows.add(match);}match.add(f);
  }
  rows.sort(Comparator.comparingDouble(row->row.stream().mapToDouble(Fragment::center).average().orElse(0)));
  StringBuilder out=new StringBuilder();for(List<Fragment> row:rows){row.sort(Comparator.comparingInt(f->f.left));for(Fragment f:row){if(out.length()>0&&out.charAt(out.length()-1)!='\n')out.append(' ');out.append(f.text.trim());}out.append('\n');}return out.toString();
 }
}
