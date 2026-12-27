package dev.titan.client;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.FrustumIntersection;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Per-draw visibility in the camera space used by the block entity's PoseStack. */
final class MachineView {
    private final FrustumIntersection frustum;
    private final Vector3f eye=new Vector3f(),center=new Vector3f();

    MachineView(Matrix4f projection,Matrix4f modelView,Matrix4f base) {
        // Forge's world pass includes the camera rotations in base and view bob in projection.
        // Leave orthographic shadows, mirrored and custom passes to the normal GPU path.
        if((modelView.properties()&Matrix4fc.PROPERTY_IDENTITY)==0
            || (base.properties()&Matrix4fc.PROPERTY_ORTHONORMAL)==0
            || Math.abs(base.determinant3x3()-1)>.001f
            || !(projection.m23()<-.5f && projection.determinant()<0)) {
            frustum=null;
            return;
        }
        var camera=new Matrix4f(projection).invert().transform(new Vector4f(0,0,1,0));
        if(!camera.isFinite() || Math.abs(camera.w)<1e-5f) {
            frustum=null;
            return;
        }
        eye.set(camera.x,camera.y,camera.z).div(camera.w);
        frustum=new FrustumIntersection(projection);
    }

    // Half-extents in local coordinates. Absolute columns bound every transformed corner.
    boolean visible(Matrix4f m,float x,float y,float z,float w,float h,float d) {
        if(frustum==null) return true;
        m.transformPosition(x,y,z,center);
        float a=Math.abs(m.m00())*w+Math.abs(m.m10())*h+Math.abs(m.m20())*d+.01f;
        float b=Math.abs(m.m01())*w+Math.abs(m.m11())*h+Math.abs(m.m21())*d+.01f;
        float c=Math.abs(m.m02())*w+Math.abs(m.m12())*h+Math.abs(m.m22())*d+.01f;
        return frustum.testAab(center.x-a,center.y-b,center.z-c,center.x+a,center.y+b,center.z+c);
    }

    // Horizontal caps and annuli on turned metal parts are single-sided.
    boolean capVisible(Matrix4f m,float y,float normalY) {
        if(frustum==null) return true;
        float a=m.m10(),b=m.m11(),c=m.m12();
        float distance=a*(eye.x-m.m30())+b*(eye.y-m.m31())+c*(eye.z-m.m32())-y*(a*a+b*b+c*c);
        return normalY*distance>=-.0001f;
    }

    // Normal is already in view space. The sample must lie on the polygon's plane.
    boolean planeVisible(Matrix4f m,float x,float y,float z,Vector3f normal) {
        if(frustum==null) return true;
        m.transformPosition(x,y,z,center);
        return normal.dot(eye.x-center.x,eye.y-center.y,eye.z-center.z)>=-.0001f;
    }

    // Bits follow RigRenderer.FACES (+Z,-Z,-X,+X,+Y,-Y). Only opaque axis-aligned boxes.
    int faces(Matrix4f m,float x,float y,float z,float w,float h,float d) {
        if(frustum==null) return 63;
        if(!visible(m,x,y,z,w*.5f,h*.5f,d*.5f)) return 0;
        float a=eye.x-center.x,b=eye.y-center.y,c=eye.z-center.z;
        float dx=m.m00()*a+m.m01()*b+m.m02()*c;
        float dy=m.m10()*a+m.m11()*b+m.m12()*c;
        float dz=m.m20()*a+m.m21()*b+m.m22()*c;
        // The eye can lie between opposing planes, e.g. on the axis of a long beam.
        // Dot products above include the uniform scale twice. Keep grazing planes.
        float half=.5f*(m.m00()*m.m00()+m.m01()*m.m01()+m.m02()*m.m02());
        float sx=half*w-.0001f,sy=half*h-.0001f,sz=half*d-.0001f;
        return (dz>=sz ? 1 : 0) | (dz<=-sz ? 2 : 0)
              |(dx<=-sx ? 4 : 0) | (dx>=sx ? 8 : 0)
              |(dy>=sy ? 16 : 0) | (dy<=-sy ? 32 : 0);
    }
}
