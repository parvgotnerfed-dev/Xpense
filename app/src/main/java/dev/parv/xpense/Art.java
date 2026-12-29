package dev.parv.xpense;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import androidx.core.graphics.PathParser;

/** Original 24dp line work, shared by the dock, categories and menu. */
final class Art extends Drawable {
    static final String[] paths={
        "M4 3V9 Q4 12 7 12Q10 12 10 9V3M7 3V21M19 3Q14 4 14 14H19M19 3V21",
        "M4 16V9L6 5Q7 4 9 4H15Q17 4 18 5L20 9V16H4M4 10H20M6 16V19M18 16V19M7 13H8M16 13H17",
        "M5 7H19L21 21H3ZM9 10V6A3 3 0 0 1 15 6V10",
        "M5 3H19V21L15.5 19L12 21L8.5 19L5 21ZM9 8H15M9 12H13",
        "M12 21L4 13C-2 6 7 0 12 7C17 0 26 6 20 13ZM9 12H15M12 9V15",
        "M4 7L18 3L20 10M4 7L7 21L22 17L20 10L5 14M8 6L12 12M14 4L18 10",
        "M3 11L12 3L21 11M5 10V21H10V15H14V21H19V10",
        "M5 10A2 2 0 1 0 5 14A2 2 0 1 0 5 10M12 10A2 2 0 1 0 12 14A2 2 0 1 0 12 10M19 10A2 2 0 1 0 19 14A2 2 0 1 0 19 10",
        "M4 20V12M12 20V4M20 20V9",
        "M20 8V6Q20 4 18 4H5Q2 4 2 7V17Q2 20 5 20H20V16M2 7Q2 9 5 9H20V12M22 12H16Q12 14 16 16H22Z",
        "M5 12H19M12 5V19",
        "M3 13L4 4L9 7Q12 6 15 7L20 4L21 13Q21 21 12 21Q3 21 3 13ZM8 12V13M16 12V13M11 16Q12 17 13 16",
        "M3 10A9 9 0 1 1 5 18M3 5V10H8M12 7V12L15 14",
        "M3 6H21M3 12H16M3 18H21",
        "M4 16L16 4Q18 2 20 4Q22 6 20 8L8 20L3 21ZM14 6L18 10",
        "M20 12H4M11 5L4 12L11 19",
        "M4 12L10 18L21 6",
        "M3 12L9 5H21V19H9ZM12 9L18 15M18 9L12 15",
        "M9 5L16 12L9 19",
        "M6 10H18Q20 10 20 13V21H4V13Q4 10 6 10ZM8 10V7A4 4 0 0 1 16 7V10M12 14V17",
        "M6 3H18Q20 3 20 5V19Q20 21 18 21H6Q4 21 4 19V5Q4 3 6 3ZM8 7H16M8 12H9M15 12H16M8 16H9M15 16H16",
        "M3 7H21M3 17H21M8 4V10M16 14V20",
        "M4 8H20M4 8L9 3M20 16H4M20 16L15 21",
        "M12 3A9 9 0 1 0 12.01 3ZM3 12H21M12 3C6 7 6 17 12 21C18 17 18 7 12 3Z",
        "M4 4H20V20H4ZM4 9H20M8 2V6M16 2V6M8 14H11",
        "M6 5A3 3 0 1 0 6 11A3 3 0 1 0 6 5M18 5A3 3 0 1 0 18 11A3 3 0 1 0 18 5M1 20Q1 12 6 14Q11 13 11 20M13 20Q13 13 18 14Q23 13 23 20"
    };
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path;
    Art(int i,int color){path=PathParser.createPathFromPathData(paths[i]);p.setColor(color);
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(1.85f);}
    public int getIntrinsicWidth(){return 24;}
    public int getIntrinsicHeight(){return 24;}
    public void draw(Canvas c){Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);c.drawPath(path,p);c.restore();}
    public void setAlpha(int a){p.setAlpha(a);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}

    static final class Bean extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final boolean sad;
        int ink=0xff492e40,cream=0xffffedce,ginger=0xfff4ac69;
        public Bean(Context c){this(c,false);}
        Bean(Context c,boolean down){super(c);sad=down;setContentDescription(sad?"Bean looks sad":"Bean is smiling");}
        void fill(Canvas c,String path,int color){
            paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawPath(PathParser.createPathFromPathData(path),paint);
        }
        void oval(Canvas c,float x,float y,float w,float h,int color){
            paint.setColor(color);paint.setStyle(Paint.Style.FILL);c.drawOval(x-w,y-h,x+w,y+h,paint);
        }
        protected void onDraw(Canvas c){
            float scale=Math.min(getWidth()/180f,getHeight()/160f);
            c.translate((getWidth()-180*scale)/2,(getHeight()-160*scale)/2); c.scale(scale,scale);
            oval(c,90,146,68,9,0x253b2248);
            fill(c,"M115 123Q157 132 151 103C148 84 174 81 172 111Q170 150 115 143Z",ginger);
            oval(c,90,115,46,36,ginger);oval(c,90,124,31,26,cream);
            oval(c,60,142,17,9,cream);oval(c,120,142,17,9,cream);
            fill(c,"M29 67L33 18Q35 6 46 13L68 29Q90 24 112 29L134 13Q146 6 147 18L151 67Q153 111 90 111Q27 111 29 67Z",ginger);
            fill(c,"M40 45L42 23L58 35ZM140 45L138 23L122 35Z",0xffe88277);
            fill(c,"M30 73Q48 83 73 58Q90 37 107 58Q132 83 150 73Q148 111 90 111Q32 111 30 73Z",cream);
            fill(c,"M77 28L83 27L82 40Q80 43 77 28M87 26H94Q90 57 87 26M97 27L104 28Q100 48 97 27",0xffdf8951);
            for(int x=62;x<=118;x+=56){
                oval(c,x,69,5.8f,7.5f,ink);oval(c,x-1.5f,66,2,2,Color.WHITE);
                oval(c,x+(x<90?-9:9),81,8,4,0xfff59a93);
            }
            fill(c,"M85 76Q90 73 95 76L90 81Z",ink);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(3);
            c.drawPath(PathParser.createPathFromPathData(sad?"M81 90Q90 81 99 90M51 59L63 54M129 59L117 54":"M80 83Q86 91 90 81Q94 91 100 83"),paint);
            oval(c,90,123,16,16,0xffeb9d2a);oval(c,90,122,13,13,0xffffd964);
            paint.setColor(ink);paint.setTextSize(18);paint.setFakeBoldText(true);c.drawText("₹",85,128,paint);
            oval(c,67,119,12,10,cream);oval(c,113,119,12,10,cream);
            fill(c,"M15 46L18 54L26 57L18 60L15 68L12 60L4 57L12 54ZM163 26L165 32L171 34L165 36L163 42L161 36L155 34L161 32Z",0xfff9bc48);
        }
    }
}
