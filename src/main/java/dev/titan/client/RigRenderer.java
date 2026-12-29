package dev.titan.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.titan.*;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

public final class RigRenderer implements BlockEntityRenderer<Rig> {
    private static final int NEAR_SQ=48*48;
    private static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath("titan","textures/weathering.png");
    private static final ResourceLocation GLOW_MAP=ResourceLocation.fromNamespaceAndPath("titan","textures/radiance.png");
    private static final ResourceLocation SHADE_MAP=ResourceLocation.fromNamespaceAndPath("titan","textures/foot.png");
    // Keep the table's storage on the renderer. Samples themselves are valid for a single draw.
    private final Long2IntOpenHashMap lightSamples=new Long2IntOpenHashMap(256);
    public RigRenderer(BlockEntityRendererProvider.Context c) {}
    @Override public boolean shouldRenderOffScreen(Rig rig) { return true; }
    @Override public int getViewDistance() { return 256; }
    @Override public boolean shouldRender(Rig rig,Vec3 camera) {
        if(rig.getBlockPos().distToCenterSqr(camera)<getViewDistance()*getViewDistance()) return true;
        // A vertical shaft can exceed 256 blocks even in the controller's own chunk.
        // Bounds use the synced layer and supports only, without looking up chunks.
        return rig.extension>0 && rig.dig().getAxis().isVertical()
            && rig.getRenderBoundingBox().distanceToSqr(camera)<NEAR_SQ;
    }

    @Override public void render(Rig rig,float partial,PoseStack poses,MultiBufferSource buffers,int light,int overlay) {
        var illumination=new MachineLighting(rig,poses.last().pose(),light,lightSamples);
        poses.pushPose();
        poses.translate(.5,.5,.5);
        poses.mulPose(Axis.YP.rotationDegrees(180-rig.front().toYRot()));
        var out=buffers.getBuffer(RenderType.entitySolid(SKIN));
        float deploy=(rig.waitingForRoom()?rig.extension:rig.motion.sample(partial,rig.extension))/Rig.DEPLOY;
        float phase=(rig.phase+(rig.state==Rig.State.CUTTING ? partial : 0))*Rig.CUT/rig.cutTicks();
        float spin=Mth.lerp(partial,rig.oldAngle,rig.angle);
        var machine=new Mesh(poses,out,illumination,light);
        machine.paint=rig.tier.paint;
        machine.foundation=rig.foundation;
        machine.wall=rig.dig().getAxis().isHorizontal();
        machine.ceiling=rig.dig()==Direction.UP;
        machine.upgrades=rig.upgradeMask();
        machine.emergency=rig.broken();
        machine.clock=rig.getLevel().getGameTime()%120+partial;
        machine.wearStage=Equipment.wearStage(rig.wearOn,rig.wear,rig.tier.life);
        var camera=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var offset=camera.subtract(rig.getBlockPos().getCenter());
        machine.cameraDepth=(float)(offset.x*rig.dig().getStepX()+offset.y*rig.dig().getStepY()+offset.z*rig.dig().getStepZ());
        machine.distant=rig.getBlockPos().distToCenterSqr(camera)>NEAR_SQ && rig.target().distToCenterSqr(camera)>NEAR_SQ;
        if(rig.dig()==Direction.DOWN && rig.has(Upgrade.SIDE_DRILL)) {
            var side=rig.side;
            machine.sideDirection=side.direction();
            machine.sideTop=side.top();
            machine.sideIndex=side.index();
            machine.sideCutting=side.cutting();
            machine.sidePhase=Math.min(Rig.CUT,(side.phase()+(side.cutting() ? partial : 0))*Rig.CUT/rig.cutTicks());
            machine.sideDeployment=(side.deployment()+(side.state()==SideDrill.State.LOWERING ? partial : 0))/SideDrill.DEPLOY;
            machine.nearSide=machine.distant && side.top()>0 && side.target(rig).distToCenterSqr(camera)<=NEAR_SQ;
        }
        machine.controls();
        machine.powerPack(deploy,spin);
        if (rig.dig()==Direction.UP) poses.mulPose(Axis.ZP.rotationDegrees(180));
        else if (machine.wall) poses.mulPose(Axis.XP.rotationDegrees(90));
        if ((rig.width&1)==0) poses.translate(-.5,0,0);
        machine.travellingHead=rig.head(partial);
        machine.draw(rig.width,rig.index,phase,deploy,spin,rig.state==Rig.State.CUTTING);
        machine.drawLights(buffers);
        poses.popPose();
    }

    private static final class Mesh extends Machine {
        final PoseStack p;
        final VertexConsumer v;
        final MachineLighting illumination;
        final MachineView view;
        private final Vector3f position=new Vector3f(),normal=new Vector3f();
        int paint,wearStage;
        final int light;
        private record Flare(Matrix4f model,float power,int color) {}
        // Packs such as Photon disable blending for the eyes pass, exposing the black
        // backing of each sprite. Leave bloom and shadows to the pack when it is active.
        final boolean overlays=!ShaderPacks.CURRENT.active();
        final List<Flare> lights=overlays ? new ArrayList<>(16) : List.of();
        final List<Matrix4f> footprints=overlays ? new ArrayList<>(10) : List.of();
        Mesh(PoseStack p,VertexConsumer v,MachineLighting illumination,int light) {
            this.p=p;
            this.v=v;
            this.illumination=illumination;
            this.light=light;
            view=new MachineView(RenderSystem.getProjectionMatrix(),RenderSystem.getModelViewMatrix(),p.last().pose());
        }
        @Override boolean visible(float x,float y,float z,float w,float h,float d) {
            return view.visible(p.last().pose(),x,y,z,w,h,d);
        }
        @Override void push(float x,float y,float z) { p.pushPose(); p.translate(x,y,z); }
        @Override void pop() { p.popPose(); }
        @Override void rx(float a) { p.mulPose(Axis.XP.rotationDegrees(a)); }
        @Override void ry(float a) { p.mulPose(Axis.YP.rotationDegrees(a)); }
        @Override void rz(float a) { p.mulPose(Axis.ZP.rotationDegrees(a)); }
        @Override void scale(float s) { p.scale(s,s,s); }

        @Override void halo(float x,float y,float z,float radius,float strength) {
            if (!overlays || strength<=0) return;
            Vector3f eye=p.last().pose().transformPosition(x,y,z,new Vector3f());
            float size=radius*p.last().pose().getScale(new Vector3f()).x;
            Matrix4f m=new Matrix4f().translation(eye.x,eye.y,eye.z+size*.28f).scale(size);
            lights.add(new Flare(m,strength*.83f,emergency ? ALARM : 0xff771e));
        }

        @Override void beam(float strength) {
            if (!overlays) return;
            // Two crossing planes along the turning lens axis keep the shaft visible from above.
            int color=emergency ? ALARM : AMBER;
            var m=new Matrix4f(p.last().pose()).translate(0,0,.68f);
            lights.add(new Flare(new Matrix4f(m).rotateX(1.5707964f).scale(.32f,1.26f,1),strength*.91f,color));
            lights.add(new Flare(m.rotateY(1.5707964f).scale(1.26f,.31f,1),strength*.91f,color));
        }

        @Override void pool(float x,float y,float z,float radius,float strength,boolean ground) {
            if (!overlays) return;
            Matrix4f m=new Matrix4f(p.last().pose()).translate(x,y,z);
            if (ground) m.rotateX(-(float)Math.PI*.5f);
            if (!illumination.surface(m)) return;
            lights.add(new Flare(m.scale(radius),strength*.64f,emergency ? ALARM : 0xff771e));
        }

        @Override void contact(float x,float z,float halfWidth,float halfDepth) {
            if (overlays && !distant) footprints.add(new Matrix4f(p.last().pose()).translate(x,-.493f,z)
                .rotateX(-(float)Math.PI*.5f).scale(halfWidth,halfDepth,1));
        }

        // A single additive pass after the opaque mesh. Depth testing keeps the light behind walls.
        void drawLights(MultiBufferSource buffers) {
            if (!footprints.isEmpty()) {
                var shadow=buffers.getBuffer(RenderType.entityTranslucent(SHADE_MAP));
                for (var m:footprints) for(int i=0;i<4;i++) {
                    int u=i==0 || i==3 ? 0 : 1, v=i<2 ? 0 : 1;
                    shadow.vertex(m,2*u-1,2*v-1,0).color(255,255,255,255)
                        .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light).normal(0,1,0).endVertex();
                }
            }
            if (lights.isEmpty()) return;
            VertexConsumer glow=buffers.getBuffer(RenderType.eyes(GLOW_MAP));
            for (Flare f:lights) {
                int red=tint(f.color>>16,f.power),green=tint(f.color>>8,f.power),blue=tint(f.color,f.power);
                for(int i=0;i<4;i++) {
                    int u=i==0 || i==3 ? 0 : 1, v=i<2 ? 0 : 1;
                    glow.vertex(f.model,2*u-1,2*v-1,0)
                        .color(red,green,blue,255)
                        .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
                }
            }
        }

        private int tile(int rgb) {
            if(paint>=0 && rgb==GOLD) return 8+paint;
            if(paint>=0 && rgb==BRASS) return 12+paint;
            return switch(rgb) {
                case RIM, IRON, SILVER -> 0;
                case GOLD -> 1;
                case SHAFT,COPPER,TURBO,GREEN,PLATE,RED_POLE,BLUE_POLE,DIAMOND,QUARTZ,SIDE_TRIM -> 2;
                case DARK, GASKET -> 3;
                case BRASS -> 4;
                case STEEL -> 5;
                case RUBBER, INK -> 6;
                default -> 7;
            };
        }
        private static int finish(int rgb) {
            return switch(rgb) {
                case SHAFT, RIM, GOLD, BRASS, STEEL, GLOW, SILVER -> 0xffffff;
                case IRON -> 0xe0dde6;
                case DARK, RUBBER -> 0xe3dfea;
                case GASKET, INK -> 0xaba8b5;
                default -> rgb;
            };
        }
        private static float u(int tile,float t) { return ((tile&3)*64+.5f+63*t)/256f; }
        private float v(int tile,float t) { return (wearStage*256+(tile>>2)*64+.5f+63*t)/2048f; }
        private static boolean emissive(int rgb) {
            return switch(rgb) {
                case LAMP,GLOW,ALARM,AMBER,FROST,LASER,0x45ffff,0x98ff37,0xff4e32 -> true;
                default -> false;
            };
        }
        private static int tint(int c,float factor) {
            return Math.min(255,(int)((c&255)*factor));
        }
        // Broad highlights on enamel, narrow moving reflections on machined metal.
        private static float shade(int tile,Vector3f n) {
            if(tile==7) return 1;
            float a=n.x,b=n.y,c=n.z;
            float h=Math.abs(-.40f*a+.44f*b+.804f*c);
            float reflection=h*h;
            reflection*=reflection;
            reflection*=reflection;
            if(tile==2) return .78f+reflection*.45f+.12f*b;
            return .92f+.075f*b-.044f*a+reflection*(tile==6 ? .04f : .16f);
        }
        // A complete NEW_ENTITY vertex lets BufferBuilder use its contiguous write path.
        // Reuse the position scratch and transform the shared normal only once per quad.
        private void vertex(Matrix4f m,float x,float y,float z,float r,float g,float b,
                            float u,float vCoord,int light) {
            m.transformPosition(x,y,z,position);
            v.vertex(position.x,position.y,position.z,r,g,b,1,u,vCoord,OverlayTexture.NO_OVERLAY,
                light,normal.x,normal.y,normal.z);
        }
        @Override void face(int rgb,float ax,float ay,float az,float bx,float by,float bz,
                            float cx,float cy,float cz,float dx,float dy,float dz) {
            float ux=bx-ax,uy=by-ay,uz=bz-az,wx=dx-ax,wy=dy-ay,wz=dz-az;
            float nx=uy*wz-uz*wy,ny=uz*wx-ux*wz,nz=ux*wy-uy*wx;
            float n=nx*nx+ny*ny+nz*nz;
            if(n<1e-14f) return;
            float length=1/(float)Math.sqrt(n);
            nx*=length; ny*=length; nz*=length;
            var m=p.last().pose();
            boolean cap=ay==by && ay==cy && ay==dy;
            if(cap && !view.capVisible(m,ay,ny)) return;
            p.last().normal().transform(nx,ny,nz,normal);
            // Turned parts have planar sides. Bent helix quads may have just one
            // front-facing triangle, so leave their two triangles to the GPU.
            if(!cap && Math.abs(nx*(cx-ax)+ny*(cy-ay)+nz*(cz-az))<1e-6f
                && !view.planeVisible(m,ax,ay,az,normal)) return;
            int material=tile(rgb), color=finish(rgb);
            float shine=shade(material,normal);
            float r=tint(color>>16,shine)/255f,g=tint(color>>8,shine)/255f,b=tint(color,shine)/255f;
            int l=emissive(rgb) ? LightTexture.FULL_BRIGHT :
                illumination.at(m,(ax+bx+cx+dx)*.25f,(ay+by+cy+dy)*.25f,(az+bz+cz+dz)*.25f);
            for (int i=0;i<4;i++) {
                float x=i==0?ax:i==1?bx:i==2?cx:dx;
                float y=i==0?ay:i==1?by:i==2?cy:dy;
                float z=i==0?az:i==1?bz:i==2?cz:dz;
                vertex(m,x,y,z,r,g,b,u(material,i==0||i==3?.93f:.07f),v(material,i<2?.12f:.88f),l);
            }
        }

        // Corners use the bits of their index as X, Y and Z signs. Outward winding per face.
        private static final int[][] FACES={
            {4,5,7,6,0,0,1}, {1,0,2,3,0,0,-1}, {0,4,6,2,-1,0,0},
            {5,1,3,7,1,0,0}, {6,7,3,2,0,1,0}, {0,1,5,4,0,-1,0}
        };
        @Override void box(float x,float y,float z,float w,float h,float d,int rgb) {
            if (w<=.0001f || h<=.0001f || d<=.0001f) return;
            // Split long beams for consistent grain density and local light. Omit internal caps.
            float length=Math.max(w,Math.max(h,d));
            int axis=w==length ? 4 : h==length ? 5 : 6;
            int count=Math.min(256,(int)Math.ceil(length/(distant ? 6f : 1.65f)));
            if(count>1 && !visible(x,y,z,w*.5f,h*.5f,d*.5f)) return;
            for(int j=0;j<count;j++) {
                float offset=length*((j+.5f)/count-.5f);
                segment(x+(axis==4?offset:0),y+(axis==5?offset:0),z+(axis==6?offset:0),
                    axis==4?w/count:w,axis==5?h/count:h,axis==6?d/count:d,rgb,axis,j,count);
            }
        }
        private void segment(float x,float y,float z,float w,float h,float d,int rgb,int axis,int part,int count) {
            Matrix4f m=p.last().pose();
            int mask=view.faces(m,x,y,z,w,h,d);
            if(mask==0) return;
            Matrix3f n=p.last().normal();
            int material=tile(rgb), color=finish(rgb);
            int l=emissive(rgb) ? LightTexture.FULL_BRIGHT : illumination.at(m,x,y,z);
            for (;mask!=0;mask&=mask-1) {
                int[] f=FACES[Integer.numberOfTrailingZeros(mask)];
                if ((part>0 && f[axis]<0) || (part<count-1 && f[axis]>0)) continue;
                n.transform(f[4],f[5],f[6],normal);
                float shine=shade(material,normal);
                float r=tint(color>>16,shine)/255f,g=tint(color>>8,shine)/255f,b=tint(color,shine)/255f;
                boolean turn=(f[4]!=0 ? d : w)<(f[5]!=0 ? d : h);
                for (int i=0;i<4;i++) {
                    int k=f[i];
                    float px=x+((k&1)==0 ? -w : w)*.5f;
                    float py=y+((k&2)==0 ? -h : h)*.5f;
                    float pz=z+((k&4)==0 ? -d : d)*.5f;
                    int a=i==0 || i==3 ? 0 : 1, bUV=i<2 ? 1 : 0;
                    vertex(m,px,py,pz,r,g,b,u(material,turn ? bUV : a),v(material,turn ? a : bUV),l);
                }
            }
        }
    }
}
