package br.com.centralresidencial;

/** Pure layout decisions; device dimensions in density-independent pixels. */
final class DashboardMetrics {
    private DashboardMetrics(){}
    static boolean wide(int width){return width>=740;}
    static boolean inlineAudio(int width){return !wide(width)&&width>=340;}
    static int heroSpace(int width,int height){
        return wide(width)?Math.max(24,Math.min(150,height-425)):Math.max(8,Math.min(80,height-540));
    }
    /** Gauge is relative to nominal 3 kW inverter; unknown values are never displayed as zero. */
    static float powerFraction(String value){
        try{
            float n=Float.parseFloat(value.trim().replace(',','.'));
            return Float.isNaN(n)||Float.isInfinite(n)||n<0?-1:Math.min(1,n/3f);
        }catch(Exception ignored){return -1;}
    }
}
