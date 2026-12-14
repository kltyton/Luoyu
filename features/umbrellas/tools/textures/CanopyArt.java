import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

import static java.lang.Math.*;

/** Authoring tool. Each canopy uses one top projection, plus a narrow strip of frame swatches. */
public class CanopyArt {
    static final int N = 128;
    static final Random rng = new Random(410337);
    static int u(double v) { return (int)max(0,min(255,round(v))); }
    static int rgba(double r,double g,double b,double a) {
        return u(r)<<16 | u(g)<<8 | u(b) | u(a)<<24;
    }
    private static void plum(Graphics2D g, int x, int y) {
        g.setColor(new Color(0xae2e25));
        for (int i = 0; i < 5; ++i) {
            double a = 2*PI*i/5;
            g.fillRect(x + (int)round(2*cos(a))-1, y + (int)round(2*sin(a))-1, 3, 3);
        }
        g.setColor(new Color(0xe14d32));
        g.fillRect(x-2,y-1,4,3);
        g.setColor(new Color(0xffcb74));
        g.fillRect(x,y,1,1);
    }

    private static void branches(Graphics2D g) {
        g.setColor(new Color(0x492c29));
        g.drawPolyline(new int[]{112,96,91,83,74,63,56,48},new int[]{92,83,76,69,67,56,55,48},8);
        g.drawPolyline(new int[]{111,95,90,83,73},new int[]{93,84,77,70,68},5);
        g.drawPolyline(new int[]{85,83,84,80,78},new int[]{71,64,58,51,40},5);
        g.drawPolyline(new int[]{74,65,59,53,44},new int[]{67,69,74,73,76},5);
        g.drawPolyline(new int[]{84,89,90},new int[]{58,52,43},3);
        for(int[] p : new int[][]{{95,81},{79,65},{83,55},{76,44},{89,48},{60,57},{50,51},{59,74},{48,75}})
            plum(g,p[0],p[1]);
        g.setColor(new Color(0xb13526));
        for(int[] p : new int[][]{{46,62},{69,39},{73,47},{60,69},{74,73},{85,78},{55,87},{34,52}})
            g.fillRect(p[0],p[1],2,2);
    }

    static void canopy(Path root, String id, boolean paper) throws IOException {
        var c = new BufferedImage(N,N,BufferedImage.TYPE_INT_ARGB);
        var normal = new BufferedImage(N,N,BufferedImage.TYPE_INT_RGB);
        double[] h = new double[N*N];
        int spokes = paper ? 12 : 8;
        for(int y=0;y<N;y++) for(int x=0;x<N;x++) {
            double xx=x-63.5, yy=y-63.5, a=atan2(yy,xx), r=hypot(xx,yy);
            double half=PI/spokes;
            double local=a-2*half*floor(a/(2*half))-half;
            double d=r*cos(local)/cos(half);
            boolean hem = d>=54.9, rib = r*sin(half-abs(local)) < .63;
            if(paper) {
                int band = d>51 ? 3 : d>45 ? 2 : d>30 ? 1 : 0;
                double tint = (rng.nextInt(7)-3) - (rib ? 29 : 0) - (local>0 ? 5 : 0);
                c.setRGB(x,y,hem ? 0xff9e2a1e : d>52 && d<53 ? 0xfff8ab49
                        : rgba(255+tint-11*band,220+tint-31*band,161+tint-26*band,255));
                h[y*N+x]=(rib ? .36 : 0)+(hem ? .25 : 0)+.075*rng.nextDouble()+.06*cos(spokes*a);
            } else {
                // Quiet clear panels with a frosted weld and a small broken glint on two facets.
                boolean flash = (x<51 && x>25 && y<58 && d>38 && d<41 && (x<34 || x>36))
                        || (x>85 && y<43 && d>46 && d<48);
                c.setRGB(x,y,hem ? 0x9fd9f1f6 : flash ? 0x9efffff3 :
                        rib ? 0x6999c4d5 : local>0 ? 0x20b5dae6 : 0x16bbdfee);
                h[y*N+x]=(rib ? .24 : 0)+(hem ? .22 : 0)+.07*cos(spokes*a);
            }
        }
        var g=c.createGraphics();
        if(paper) branches(g);
        int[] colors={0x627586,0xf5f5e9,0xb6d5da,0xe2a354,0x7a3d23,0xb32122,0xffc157,0xf3ae75};
        for(int i=0;i<colors.length;i++){
            g.setColor(new Color(colors[i]));
            g.fillRect(i*16,0,16,5);
            g.setColor(new Color(0x1d554633,true));
            g.drawLine(i*16,3,i*16+15,3);
        }
        g.dispose();
        for(int y=1;y<N-1;y++) for(int x=1;x<N-1;x++){
            int i=y*N+x;
            double dx=h[i-1]-h[i+1],dy=h[i-N]-h[i+N];
            double z=127/sqrt(1+dx*dx+dy*dy);
            normal.setRGB(x,y,rgba(128+dx*z,128+dy*z,128+z,255));
        }
        Files.createDirectories(root.resolve("canopy"));
        ImageIO.write(c,"png",root.resolve("canopy/"+id+".png").toFile());
        ImageIO.write(normal,"png",root.resolve("canopy/"+id+"_n.png").toFile());
        var sprite=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        g=sprite.createGraphics();
        g.rotate(.55,16,14);
        g.setColor(new Color(paper?0x733720:0x627384));
        g.fillRect(15,3,2,24);
        g.setColor(new Color(paper?0xb22a22:0xf5f6ee));
        g.fillRect(15,23,2,5);
        if(!paper){g.fillRect(12,27,4,2);g.fillRect(11,25,2,3);}
        int[] xs={2,5,11,16,21,27,30};
        int[] ys=paper?new int[]{14,12,9,7,9,12,14}:new int[]{14,9,6,5,6,9,14};
        g.setColor(new Color(paper?0xffffc271:0xaeb2dcec,true));
        g.fillPolygon(xs,ys,7);
        g.setColor(new Color(paper?0x9f301f:0x819dac));
        g.drawPolygon(xs,ys,7);
        g.drawLine(16,ys[3],9,14);
        g.drawLine(16,ys[3],22,14);
        g.setColor(new Color(paper?0xcb3b22:0xffffff));
        g.drawLine(8,11,11,9);
        g.drawLine(20,10,23,11);
        g.dispose();
        Files.createDirectories(root.resolve("item"));
        ImageIO.write(sprite,"png",root.resolve("item/"+id+".png").toFile());
    }
    public static void main(String[] args) throws IOException {
        canopy(Path.of(args[0]),"clear_umbrella",false);
        canopy(Path.of(args[0]),"oil_paper_umbrella",true);
    }
}
