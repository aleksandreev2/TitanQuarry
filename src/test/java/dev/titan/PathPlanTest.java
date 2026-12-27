package dev.titan;

import java.util.HashSet;
import static dev.titan.PathPlan.*;

public class PathPlanTest {
    @org.junit.Test public void smoothlyCorrectNetworkDriftAndReverse() {
        Travel drive=new Travel();
        drive.advance(9,32,true,160);
        drive.advance(9,33,true,160);
        assert drive.sample(.5f,33)==32.5f;
        drive.advance(9,31,true,160);
        float after=drive.sample(1,31);
        assert after>=33 && after<=34 : "server update moved the arms backwards";
        drive.advance(9,39,true,160);
        assert drive.sample(0,39)==after;
        assert drive.sample(1,39)-after<1.5f;
        float before=drive.sample(1,39);
        drive.advance(9,38,false,160);
        assert drive.sample(0,38)==before;
        assert drive.sample(1,38)<=before;
        drive.advance(5,1,true,160);
        assert drive.sample(1,1)==1 : "stale arms survived a width change";
    }
    @org.junit.Test public void continuousPathThroughAllLayers() {
        assert cell(5,0).equals(new Cell(-2,1,1)) : "first block must be below the near left edge";
        assert cell(5,5).equals(new Cell(2,2,1)) : "no jump when changing rows";
        assert cell(5,25).equals(new Cell(2,5,2)) : "next layer starts directly under last block";
        for (int w : new int[]{5,9,15}) {
            var seen = new HashSet<Cell>();
            Cell prev = null;
            for (int i=0; i<w*w*128; i++) {
                Cell c = cell(w,i);
                assert seen.add(c);
                assert Math.abs(c.x()) <= w/2 && c.forward()>=1 && c.forward()<=w;
                assert c.depth()==1+i/(w*w);
                if (prev != null) assert Math.abs(prev.x()-c.x()) + Math.abs(prev.forward()-c.forward())
                    + Math.abs(prev.depth()-c.depth()) == 1 : "teleport between cuts";
                prev = c;
            }
        }
    }
    @org.junit.Test public void useFuelWithoutUnderflow() {
        assert afterCut(1600) == 1550 && afterCut(1) == 0;
    }
    @org.junit.Test public void evenWidthCoversExactly128BlocksWithoutJumping() {
        for (int w:new int[]{6,16,32,64,126,128}) {
            var positions=new HashSet<Cell>();
            Cell prev=null;
            for (int i=0;i<=w*w;i++) {
                Cell c=cell(w,i);
                assert positions.add(c) && c.x()>=-w/2 && c.x()<w/2;
                if(prev!=null) assert Math.abs(c.x()-prev.x())+Math.abs(c.forward()-prev.forward())+
                    Math.abs(c.depth()-prev.depth())==1;
                prev=c;
            }
            float left=head(w,0,14,1).x(), right=head(w,w-1,14,1).x();
            assert left==-right && right==(w-1)*.5f : "carriage must stay centred on even footprints";
        }
    }
    @org.junit.Test public void raiseAndAlignCuttingHead() {
        assert head(5,0,14,1).equals(new Head(-2,-.5f,-1,0)) : "bit must meet first block surface";
        assert head(5,25,14,1).equals(new Head(2,-1.5f,-5,0)) : "missed second layer";
        assert head(5,25,0,1).equals(head(5,24,14,1)) : "head jumped between layers";
        assert head(9,5,4,1).lift()>0 : "bit must lift for travel";
        assert head(9,0,0,0).x()==0 : "carriage must start in core";
        assert smooth(-1)==0 && smooth(0.5f)==0.5f && smooth(1.1f)==1;
    }
}
