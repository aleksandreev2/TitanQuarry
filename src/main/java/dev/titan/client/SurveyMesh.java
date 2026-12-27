package dev.titan.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.titan.DigArea;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Coordinates are measured from the outside corner of the first block, in blocks. */
final class SurveyMesh {
    private static final int AQUA=0x37fff1, WHITE=0xe1fffb, AMBER=0xffac19;
    private static final BufferBuilder BUFFER=new BufferBuilder(65536);
    private final Matrix4f pose;
    private final int n;
    private final float time,stroke;

    SurveyMesh(Matrix4f view,Vec3 eye,DigArea area,float time) {
        n=area.side();
        this.time=time;
        Vec3 p=area.origin().subtract(eye),u=area.across(),v=area.along(),w=area.normal();
        // Subtract the eye before casting: at large world coordinates floats lose entire blocks.
        pose=new Matrix4f(view).mul(new Matrix4f(
            (float)u.x,(float)u.y,(float)u.z,0,
            (float)v.x,(float)v.y,(float)v.z,0,
            (float)w.x,(float)w.y,(float)w.z,0,
            (float)p.x,(float)p.y,(float)p.z,1));
        stroke=Math.min(.32f,Math.max(.075f,(float)area.point(n*.5,n*.5,0).distanceTo(eye)*.004f));
    }

    void draw() {
        var shader=RenderSystem.getShader();
        var tint=RenderSystem.getShaderColor().clone();
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA,GL11.GL_ONE,GL11.GL_ONE_MINUS_SRC_ALPHA);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            BUFFER.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            surface();
            outline(false);
            BufferUploader.drawWithShader(BUFFER.end());

            // A subdued outline only where the frame or terrain hides the cutting plane.
            RenderSystem.depthFunc(GL11.GL_GREATER);
            BUFFER.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            outline(true);
            BufferUploader.drawWithShader(BUFFER.end());
        } finally {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(tint[0],tint[1],tint[2],tint[3]);
            RenderSystem.setShader(()->shader);
        }
    }

    private void vertex(float x,float y,float z,int color,int alpha) {
        BUFFER.vertex(pose,x,y,z).color(color>>16&255,color>>8&255,color&255,alpha).endVertex();
    }
    private void rect(float x,float y,float x2,float y2,int rgb,int alpha) {
        vertex(x,y,.026f,rgb,alpha);
        vertex(x2,y,.026f,rgb,alpha);
        vertex(x2,y2,.026f,rgb,alpha);
        vertex(x,y2,.026f,rgb,alpha);
    }
    private void edge(float lo,float hi,float thickness,int rgb,int alpha) {
        rect(lo,lo,hi,lo+thickness,rgb,alpha);
        rect(lo,hi-thickness,hi,hi,rgb,alpha);
        rect(lo,lo+thickness,lo+thickness,hi-thickness,rgb,alpha);
        rect(hi-thickness,lo+thickness,hi,hi-thickness,rgb,alpha);
    }

    private void surface() {
        rect(0,0,n,n,0x00c8d4,29);
        int step=n<=16 ? 1 : n<=40 ? 2 : 8;
        float line=stroke*.23f;
        for(int i=step;i<n;i+=step) {
            rect(i-line,0,i+line,n,AQUA,110);
            rect(0,i-line,n,i+line,AQUA,110);
        }
        edge(0,n,stroke*3,0x00ebe7,53);
        edge(0,n,stroke*1.7f,0x00dadb,110);
        float dash=stroke*.45f;
        for(int i=1;i<n;i++) {
            float length=stroke*(i%5==0 ? 4.1f : 2.45f);
            rect(i-dash,0,i+dash,length,WHITE,206);
            rect(i-dash,n-length,i+dash,n,WHITE,206);
            rect(0,i-dash,length,i+dash,WHITE,206);
            rect(n-length,i-dash,n,i+dash,WHITE,206);
        }
        // The survey line travels clockwise along the edge. Work is proportional to perimeter only.
        float x=(time%80)/80*(n-1);
        rect(x,0,x+1,stroke*1.6f,WHITE,225);
        rect(n-stroke*1.6f,x,n,x+1,WHITE,225);
        rect(n-x-1,n-stroke*1.6f,n-x,n,WHITE,225);
        rect(0,n-x-1,stroke*1.6f,n-x,WHITE,225);
        rect(0,0,1,1,AMBER,135+(int)(29*Math.sin(time*Math.PI/20)));
        edge(.12f,.88f,.042f,0xffe187,230);
    }

    private void outline(boolean behind) {
        edge(0,n,stroke,AQUA,behind ? 113 : 255);
        for(int i=0;i<4;i++) {
            int rgb=i==0 ? AMBER : WHITE;
            int alpha=behind ? 100 : 255;
            float x=(i&1)==0 ? 0 : n, y=i<2 ? 0 : n;
            float dx=x==0 ? 1 : -1, dy=y==0 ? 1 : -1;
            float shortSide=stroke*2,longSide=Math.max(.82f,stroke*5);
            rect(x,y,x+dx*longSide,y+dy*shortSide,rgb,alpha);
            rect(x,y,x+dx*shortSide,y+dy*longSide,rgb,alpha);
            if(!behind) {
                // Crossed strips stay legible when viewed level with the ground.
                float h=Math.max(.42f,stroke*3);
                vertex(x,y,.02f,rgb,230); vertex(x+dx*stroke,y,.02f,rgb,230);
                vertex(x+dx*stroke,y,h,rgb,100); vertex(x,y,h,rgb,100);
                vertex(x,y,.02f,rgb,230); vertex(x,y+dy*stroke,.02f,rgb,230);
                vertex(x,y+dy*stroke,h,rgb,100); vertex(x,y,h,rgb,100);
            }
        }
        edge(0,1,Math.min(.11f,stroke*1.45f),AMBER,behind ? 145 : 255);
    }
}
