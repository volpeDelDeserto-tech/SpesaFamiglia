package it.famiglia.spesa;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;
public class OcrLayoutTest {
 @Test public void joinsSeparatedPriceColumn(){List<OcrLayout.Fragment> in=Arrays.asList(new OcrLayout.Fragment("PASTA",0,10,120,30),new OcrLayout.Fragment("LATTE",0,45,120,65),new OcrLayout.Fragment("1,20 A",250,11,330,31),new OcrLayout.Fragment("1,50 B",250,46,330,66));assertEquals("PASTA 1,20 A\nLATTE 1,50 B\n",OcrLayout.reconstruct(in));}
 @Test public void doesNotJoinConsecutiveOverlappingLines(){List<OcrLayout.Fragment> in=Arrays.asList(new OcrLayout.Fragment("PASTA",0,10,100,30),new OcrLayout.Fragment("BARILLA",0,20,100,40));assertEquals("PASTA\nBARILLA\n",OcrLayout.reconstruct(in));}
 @Test public void handlesEmpty(){assertEquals("",OcrLayout.reconstruct(Collections.emptyList()));}
}
