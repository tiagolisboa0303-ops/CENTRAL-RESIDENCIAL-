package br.com.centralresidencial;

public final class DashboardMetricsTest {
    private static void check(boolean value,String name){if(!value)throw new AssertionError(name);}
    public static void main(String[] args){
        check(!DashboardMetrics.wide(400)&&DashboardMetrics.inlineAudio(400),"half screen");
        check(!DashboardMetrics.inlineAudio(300)&&!DashboardMetrics.wide(300),"narrow split");
        check(DashboardMetrics.wide(800)&&!DashboardMetrics.inlineAudio(800),"wide dashboard");
        check(DashboardMetrics.heroSpace(400,480)==8,"compact height");
        check(DashboardMetrics.heroSpace(800,900)==150,"wide hero limit");
        check(Math.abs(DashboardMetrics.powerFraction("1,53")-.51f)<.001,"gauge decimal comma");
        check(DashboardMetrics.powerFraction("0")==0&&DashboardMetrics.powerFraction("3.5")==1,"gauge bounds");
        check(DashboardMetrics.powerFraction("—")==-1&&DashboardMetrics.powerFraction("NaN")==-1&&DashboardMetrics.powerFraction("-1")==-1,"unknown is not zero");
        System.out.println("Premium dashboard metrics: all checks passed.");
    }
}
