package com.philco.ultra777.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small vector-like glyphs drawn at display resolution without image allocations. */
final class TvGlyphView extends View {
    static final int PLAY=0, ANTENNA=1, RECEIVER=2, RCA=3, HDMI1=4, HDMI2=5,
            APPS=6, SETTINGS=7, WEATHER=8, WIFI=9, VOLUME=10, SCENE=11,
            BRIGHTNESS=12, BACKLIGHT=13, STANDBY=14, MUSIC=15, GAMING=16, YOUTUBE=17,
            NEWS=18;
    private static final int[] RCA_COLORS={0xFFFFD34F,0xFFE95F5F,0xFF72C987};
    private static final int[] APP_COLORS={0xFFFF625E,0xFFFFC04D,0xFF55D69A,0xFF54B7F2,
            0xFFAA7AF6,0xFFF276BC,0xFF76D6D1,0xFFE6EAFF,0xFF7FE0FF};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    // Unknown/offline is a neutral cloud, never a fabricated sunny forecast.
    private int type, color = 0xFFFFFFFF, level = 3, weatherCode = -1;
    private boolean muted;

    TvGlyphView(Context context, int type, int color) { super(context); this.type=type; this.color=color; }
    void setLevel(int level) { this.level=Math.max(0,Math.min(4,level)); invalidate(); }
    void setMuted(boolean muted) { this.muted=muted; invalidate(); }
    void setWeatherCode(int code) { weatherCode=code; invalidate(); }
    void setColor(int value) { if (color != value) { color=value; invalidate(); } }
    /** Troca o glifo em tempo de execucao (a pilula compacta da Home usa um so view). */
    void setType(int value) { if (type != value) { type=value; invalidate(); } }
    int getLevel() { return level; }
    boolean isMuted() { return muted; }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(), h=getHeight(), s=Math.min(w,h), cx=w/2f, cy=h/2f;
        p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.055f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        switch(type) {
            case PLAY: drawPlay(c,cx,cy,s); break;
            case ANTENNA: drawAntenna(c,cx,cy,s); break;
            case RECEIVER: drawReceiver(c,cx,cy,s); break;
            case RCA: drawRca(c,cx,cy,s); break;
            case HDMI1: drawHdmi(c,cx,cy,s,"1"); break;
            case HDMI2: drawHdmi(c,cx,cy,s,"2"); break;
            case APPS: drawApps(c,cx,cy,s); break;
            case SETTINGS: drawGear(c,cx,cy,s); break;
            case WEATHER: drawWeather(c,cx,cy,s); break;
            case WIFI: drawWifi(c,cx,cy,s); break;
            case VOLUME: drawVolume(c,cx,cy,s); break;
            case SCENE: drawScene(c,cx,cy,s); break;
            case BRIGHTNESS: drawBrightness(c,cx,cy,s); break;
            case BACKLIGHT: drawBacklight(c,cx,cy,s); break;
            case STANDBY: drawStandby(c,cx,cy,s); break;
            case MUSIC: drawMusic(c,cx,cy,s); break;
            case GAMING: drawGaming(c,cx,cy,s); break;
            case YOUTUBE: drawYoutube(c,cx,cy,s); break;
            case NEWS: drawNews(c,cx,cy,s); break;
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Alpha variant of the accent color without allocating a Color object. */
    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
    // Soft-cornered play mark: fill plus a same-color round-joined stroke.
    private void drawPlay(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        path.rewind(); path.moveTo(x-s*.23f,y-s*.32f); path.lineTo(x+s*.34f,y); path.lineTo(x-s*.23f,y+s*.32f); path.close();
        c.drawPath(path,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.10f); p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);
    }
    // Beamed eighth-note pair: round heads, slim stems and a thick rising beam.
    private void drawMusic(Canvas c,float x,float y,float s) {
        float headY=y+s*.24f, leftStem=x-s*.13f, rightStem=x+s*.37f;
        float beamLeft=y-s*.14f, beamRight=y-s*.30f;
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawCircle(x-s*.24f,headY,s*.115f,p);
        c.drawCircle(x+s*.26f,headY+s*.02f,s*.115f,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.055f);
        c.drawLine(leftStem,headY,leftStem,beamLeft,p);
        c.drawLine(rightStem,headY+s*.02f,rightStem,beamRight,p);
        p.setStrokeWidth(s*.12f);
        c.drawLine(leftStem,beamLeft,rightStem,beamRight,p);
        p.setStrokeWidth(s*.055f); p.setStyle(Paint.Style.FILL);
    }
    // Jornal: folha com manchete, duas colunas de texto e um bloco de imagem.
    private void drawNews(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.06f);
        r.set(x-s*.38f,y-s*.30f,x+s*.38f,y+s*.30f);
        c.drawRoundRect(r,s*.07f,s*.07f,p);
        p.setStrokeWidth(s*.09f);
        c.drawLine(x-s*.26f,y-s*.14f,x+s*.02f,y-s*.14f,p);
        p.setStrokeWidth(s*.055f);
        c.drawLine(x-s*.26f,y+s*.01f,x-s*.08f,y+s*.01f,p);
        c.drawLine(x-s*.26f,y+s*.15f,x-s*.08f,y+s*.15f,p);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x33));
        r.set(x+s*.04f,y-s*.01f,x+s*.26f,y+s*.19f);
        c.drawRoundRect(r,s*.03f,s*.03f,p);
    }
    // Television: bunny-ear antenna, glass screen inset and a live LED on the bezel.
    private void drawAntenna(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.06f);
        c.drawLine(x-s*.11f,y-s*.19f,x-s*.31f,y-s*.45f,p);
        c.drawLine(x+s*.11f,y-s*.19f,x+s*.31f,y-s*.45f,p);
        r.set(x-s*.46f,y-s*.19f,x+s*.46f,y+s*.36f);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x26)); c.drawRoundRect(r,s*.11f,s*.11f,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); c.drawRoundRect(r,s*.11f,s*.11f,p);
        r.set(x-s*.35f,y-s*.09f,x+s*.35f,y+s*.26f);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x3D)); c.drawRoundRect(r,s*.07f,s*.07f,p);
        p.setColor(0xE6FFFFFF); c.drawCircle(x+s*.27f,y+s*.31f,Math.max(1.3f,s*.042f),p);
        p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.055f);
        c.drawLine(x-s*.30f,y+s*.36f,x-s*.30f,y+s*.45f,p);
        c.drawLine(x+s*.30f,y+s*.36f,x+s*.30f,y+s*.45f,p);
    }
    // Set-top box: glass body, front display slit, power LED and a cable lead.
    private void drawReceiver(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.05f); p.setColor(withAlpha(color,0xAA));
        path.rewind(); path.moveTo(x-s*.28f,y+s*.34f);
        path.cubicTo(x-s*.34f,y+s*.47f,x-s*.06f,y+s*.47f,x+s*.06f,y+s*.41f);
        c.drawPath(path,p);
        r.set(x-s*.46f,y-s*.16f,x+s*.46f,y+s*.30f);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x26)); c.drawRoundRect(r,s*.09f,s*.09f,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(s*.06f); c.drawRoundRect(r,s*.09f,s*.09f,p);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x66));
        r.set(x-s*.30f,y+s*.05f,x-s*.02f,y+s*.14f); c.drawRoundRect(r,s*.035f,s*.035f,p);
        p.setColor(0xE6FFFFFF); c.drawCircle(x+s*.28f,y+s*.095f,Math.max(1.3f,s*.045f),p);
        p.setStyle(Paint.Style.STROKE); p.setColor(withAlpha(color,0x88)); p.setStrokeWidth(s*.045f);
        r.set(x-s*.17f,y-s*.48f,x+s*.17f,y-s*.16f); c.drawArc(r,200,140,false,p);
        r.set(x-s*.30f,y-s*.57f,x+s*.30f,y-s*.07f); c.drawArc(r,205,130,false,p);
    }
    // Composite video: glossy cable connectors with soft outer rings.
    private void drawRca(Canvas c,float x,float y,float s) {
        for(int i=0;i<3;i++){
            float cx=x+(i-1)*s*.27f;
            p.setColor(RCA_COLORS[i]); p.setStyle(Paint.Style.FILL); c.drawCircle(cx,y,s*.135f,p);
            p.setColor(0x55FFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.03f); c.drawCircle(cx,y,s*.175f,p);
            p.setColor(0x73FFFFFF); p.setStyle(Paint.Style.FILL); c.drawCircle(cx-s*.04f,y-s*.045f,s*.038f,p);
        }
    }
    private void drawHdmi(Canvas c,float x,float y,float s,String n) {
        // HDMI jack silhouette with its port number above and a compact HDMI wordmark.
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(s*.30f);c.drawText(n,x,y-s*.12f,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s*.045f);
        path.rewind();path.moveTo(x-s*.40f,y-s*.02f);path.lineTo(x+s*.40f,y-s*.02f);
        path.lineTo(x+s*.30f,y+s*.31f);path.lineTo(x-s*.30f,y+s*.31f);path.close();c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);p.setTextSize(s*.19f);c.drawText("HDMI",x,y+s*.22f,p);p.setStyle(Paint.Style.STROKE);
    }
    // Colorful app grid: nine rounded tiles, no hollow center.
    private void drawApps(Canvas c,float x,float y,float s) {
        int k=0;
        p.setStyle(Paint.Style.FILL);
        for(int row=-1;row<=1;row++)for(int col=-1;col<=1;col++){
            p.setColor(APP_COLORS[k++ % APP_COLORS.length]);
            r.set(x+col*s*.23f-s*.077f,y+row*s*.23f-s*.077f,x+col*s*.23f+s*.077f,y+row*s*.23f+s*.077f);
            c.drawRoundRect(r,s*.042f,s*.042f,p);
        }
    }
    // Gamepad: glass body with grips, plus a bright D-pad and two action buttons.
    private void drawGaming(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x33));
        r.set(x-s*.47f,y-s*.26f,x+s*.47f,y+s*.21f); c.drawRoundRect(r,s*.20f,s*.20f,p);
        r.set(x-s*.45f,y+s*.02f,x-s*.21f,y+s*.42f); c.drawRoundRect(r,s*.10f,s*.10f,p);
        r.set(x+s*.21f,y+s*.02f,x+s*.45f,y+s*.42f); c.drawRoundRect(r,s*.10f,s*.10f,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(s*.05f);
        r.set(x-s*.47f,y-s*.26f,x+s*.47f,y+s*.21f); c.drawRoundRect(r,s*.20f,s*.20f,p);
        p.setColor(0xE6FFFFFF); p.setStrokeWidth(s*.075f);
        c.drawLine(x-s*.31f,y-s*.025f,x-s*.14f,y-s*.025f,p);
        c.drawLine(x-s*.225f,y-s*.11f,x-s*.225f,y+s*.06f,p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x+s*.20f,y-s*.035f,s*.048f,p);
        c.drawCircle(x+s*.31f,y+s*.055f,s*.048f,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(s*.055f);
    }
    // Streaming badge: filled rounded screen with the classic white play mark.
    private void drawYoutube(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        r.set(x-s*.48f,y-s*.33f,x+s*.48f,y+s*.33f); c.drawRoundRect(r,s*.17f,s*.17f,p);
        p.setColor(0xF2FFFFFF);
        path.rewind(); path.moveTo(x-s*.09f,y-s*.15f); path.lineTo(x+s*.16f,y); path.lineTo(x-s*.09f,y+s*.15f); path.close();
        c.drawPath(path,p);
        p.setColor(color);
    }
    // Modern gear: eight rounded teeth over a ring, with a solid hub.
    private void drawGear(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.125f);
        for(int i=0;i<8;i++){
            double a=Math.PI*i/4.0;
            float cos=(float)Math.cos(a), sin=(float)Math.sin(a);
            c.drawLine(x+cos*s*.26f,y+sin*s*.26f,x+cos*s*.39f,y+sin*s*.39f,p);
        }
        p.setStrokeWidth(s*.10f); c.drawCircle(x,y,s*.27f,p);
        p.setStyle(Paint.Style.FILL); c.drawCircle(x,y,s*.115f,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s*.055f);
    }
    private void drawWeather(Canvas c,float x,float y,float s) {
        boolean clear = weatherCode == 0;
        boolean fog = weatherCode == 45 || weatherCode == 48;
        boolean partlyCloudy = weatherCode == 1 || weatherCode == 2;
        boolean snow = (weatherCode >= 71 && weatherCode <= 77) || weatherCode == 85 || weatherCode == 86;
        boolean storm = weatherCode >= 95;
        boolean rain = (weatherCode >= 51 && weatherCode <= 67) ||
                (weatherCode >= 80 && weatherCode <= 82);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s*.045f);
        if (clear || partlyCloudy) {
            float sunX=x-s*.17f, sunY=y-s*.17f;
            p.setColor(0xFFFFC857);
            for(int i=0;i<8;i++){double a=Math.PI*i/4;float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
                c.drawLine(sunX+dx*s*.25f,sunY+dy*s*.25f,sunX+dx*s*.34f,sunY+dy*s*.34f,p);}
            p.setStyle(Paint.Style.FILL);c.drawCircle(sunX,sunY,s*.17f,p);
        }
        if (clear) return;
        if (fog) {
            p.setColor(0xFFB9D7E8);p.setStrokeWidth(s*.055f);
            for(int i=0;i<3;i++){float yy=y-s*.04f+i*s*.17f;
                c.drawLine(x-s*.34f,yy,x+s*.34f,yy,p);}
            return;
        }
        if (weatherCode < 0) {
            // Neutral cloud for unknown data; never imply a sunny forecast.
            drawCloud(c, x, y, s*.94f, 0xFFE6EDF5);
            return;
        }
        drawCloud(c, x+(partlyCloudy ? s*.09f : 0f), y+(partlyCloudy ? s*.10f : 0f),
                s*(partlyCloudy ? .78f : .94f), 0xFFF4F8FC);
        if (rain) {
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s*.045f);p.setColor(0xFF63CFFF);
            for(int i=0;i<3;i++){float dropX=x-s*.20f+i*s*.20f;
                c.drawLine(dropX,y+s*.26f,dropX-s*.055f,y+s*.39f,p);}
        } else if (snow) {
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s*.035f);p.setColor(0xFF9BE6FF);
            for(int i=0;i<3;i++){float sx=x-s*.19f+i*s*.19f, sy=y+s*.31f;
                c.drawLine(sx-s*.045f,sy-s*.045f,sx+s*.045f,sy+s*.045f,p);
                c.drawLine(sx-s*.045f,sy+s*.045f,sx+s*.045f,sy-s*.045f,p);}
        } else if (storm) {
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFD166);
            path.rewind();path.moveTo(x+s*.02f,y+s*.22f);path.lineTo(x-s*.09f,y+s*.39f);
            path.lineTo(x+s*.01f,y+s*.39f);path.lineTo(x-s*.02f,y+s*.46f);
            path.lineTo(x+s*.15f,y+s*.32f);path.lineTo(x+s*.06f,y+s*.32f);path.close();c.drawPath(path,p);
        }
    }
    private void drawCloud(Canvas c,float x,float y,float s,int color) {
        p.setColor(color);p.setStyle(Paint.Style.FILL);
        path.rewind();
        path.moveTo(x-s*.37f,y+s*.18f);
        path.cubicTo(x-s*.47f,y+s*.15f,x-s*.48f,y-s*.01f,x-s*.36f,y-s*.08f);
        path.cubicTo(x-s*.31f,y-s*.23f,x-s*.12f,y-s*.24f,x-s*.03f,y-s*.10f);
        path.cubicTo(x+s*.07f,y-s*.31f,x+s*.37f,y-s*.25f,x+s*.39f,y-s*.02f);
        path.cubicTo(x+s*.48f,y+s*.01f,x+s*.46f,y+s*.20f,x+s*.34f,y+s*.21f);
        path.lineTo(x-s*.37f,y+s*.21f);path.close();c.drawPath(path,p);
    }
    private void drawWifi(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(level >= 3 ? 0xFFF7FAFF : 0x667E91A6);
        path.rewind();
        path.moveTo(x-s*.46f,y-s*.07f);
        path.cubicTo(x-s*.22f,y-s*.34f,x+s*.22f,y-s*.34f,x+s*.46f,y-s*.07f);
        path.lineTo(x+s*.32f,y+s*.08f);
        path.cubicTo(x+s*.14f,y-s*.10f,x-s*.14f,y-s*.10f,x-s*.32f,y+s*.08f);
        path.close();c.drawPath(path,p);

        p.setColor(level >= 2 ? 0xFFF7FAFF : 0x667E91A6);
        path.rewind();path.moveTo(x-s*.29f,y+s*.12f);
        path.cubicTo(x-s*.13f,y-s*.06f,x+s*.13f,y-s*.06f,x+s*.29f,y+s*.12f);
        path.lineTo(x+s*.15f,y+s*.26f);
        path.cubicTo(x+s*.07f,y+s*.17f,x-s*.07f,y+s*.17f,x-s*.15f,y+s*.26f);
        path.close();c.drawPath(path,p);

        p.setColor(level > 0 ? 0xFFF7FAFF : 0x667E91A6);
        c.drawCircle(x,y+s*.36f,Math.max(1.5f,s*.075f),p);
        if(level==0){p.setColor(0xCCFFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.5f,s*.07f));
            c.drawLine(x-s*.37f,y-s*.28f,x+s*.37f,y+s*.28f,p);}
    }
    private void drawVolume(Canvas c,float x,float y,float s) {
        path.rewind();path.moveTo(x-s*.43f,y-s*.13f);path.lineTo(x-s*.23f,y-s*.13f);path.lineTo(x-s*.03f,y-s*.30f);path.lineTo(x-s*.03f,y+s*.30f);path.lineTo(x-s*.23f,y+s*.13f);path.lineTo(x-s*.43f,y+s*.13f);path.close();c.drawPath(path,p);
        p.setStrokeWidth(s*.065f);
        if (muted) {
            c.drawLine(x+s*.08f,y-s*.17f,x+s*.38f,y+s*.17f,p);
            c.drawLine(x+s*.38f,y-s*.17f,x+s*.08f,y+s*.17f,p);
            return;
        }
        if(level>0){r.set(x-s*.18f,y-s*.27f,x+s*.36f,y+s*.27f);c.drawArc(r,-58,116,false,p);}
        if(level>2){r.set(x-s*.12f,y-s*.40f,x+s*.46f,y+s*.40f);c.drawArc(r,-52,104,false,p);}
    }
    // Landscape frame: glass body, filled mountain range and a low sun.
    private void drawScene(Canvas c,float x,float y,float s) {
        r.set(x-s*.46f,y-s*.36f,x+s*.46f,y+s*.36f);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0x22)); c.drawRoundRect(r,s*.12f,s*.12f,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(s*.055f); c.drawRoundRect(r,s*.12f,s*.12f,p);
        p.setStyle(Paint.Style.FILL); p.setColor(withAlpha(color,0xB3));
        c.drawCircle(x+s*.24f,y-s*.15f,s*.075f,p);
        p.setColor(withAlpha(color,0xB8));
        path.rewind();
        path.moveTo(x-s*.40f,y+s*.30f); path.lineTo(x-s*.14f,y-s*.04f);
        path.lineTo(x+s*.02f,y+s*.15f); path.lineTo(x+s*.18f,y-s*.06f);
        path.lineTo(x+s*.40f,y+s*.30f); path.close();
        c.drawPath(path,p);
        p.setStyle(Paint.Style.STROKE); p.setColor(color);
    }
    private void drawBrightness(Canvas c,float x,float y,float s) {
        c.drawCircle(x,y,s*.19f,p);
        for(int i=0;i<8;i++){double a=Math.PI*i/4;float r1=s*.31f,r2=s*.43f;
            c.drawLine(x+(float)Math.cos(a)*r1,y+(float)Math.sin(a)*r1,
                    x+(float)Math.cos(a)*r2,y+(float)Math.sin(a)*r2,p);}
    }
    private void drawBacklight(Canvas c,float x,float y,float s) {
        r.set(x-s*.37f,y-s*.29f,x+s*.37f,y+s*.29f);c.drawRoundRect(r,s*.07f,s*.07f,p);
        c.drawLine(x-s*.19f,y+s*.38f,x+s*.19f,y+s*.38f,p);
        c.drawLine(x,y+s*.29f,x,y+s*.38f,p);
        r.set(x-s*.23f,y-s*.15f,x+s*.23f,y+s*.15f);c.drawArc(r,-70,140,false,p);
    }
    // Power symbol: soft halo ring, bold arc and rounded stem.
    private void drawStandby(Canvas c,float x,float y,float s) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(withAlpha(color,0x33)); p.setStrokeWidth(s*.19f);
        r.set(x-s*.34f,y-s*.34f,x+s*.34f,y+s*.34f); c.drawArc(r,45,270,false,p);
        p.setColor(color); p.setStrokeWidth(s*.085f);
        r.set(x-s*.34f,y-s*.34f,x+s*.34f,y+s*.34f); c.drawArc(r,45,270,false,p);
        c.drawLine(x,y-s*.44f,x,y-s*.04f,p);
    }
}
