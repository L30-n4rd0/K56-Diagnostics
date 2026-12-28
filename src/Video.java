package br.k56.diagnostico;
import android.opengl.*;
import org.json.*;
class Video{
 static String info(){
  JSONObject o=new JSONObject();
  EGLDisplay d=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
  try{
   int[] n=new int[1];
   if(!EGL14.eglInitialize(d,n,0,n,0))return "{}";
   EGLConfig[] cfg=new EGLConfig[1];
   if(!EGL14.eglChooseConfig(d,new int[]{EGL14.EGL_SURFACE_TYPE,1,EGL14.EGL_RENDERABLE_TYPE,4,EGL14.EGL_NONE},0,cfg,0,1,n,0)||n[0]==0)return "{}";
   EGLContext c=EGL14.eglCreateContext(d,cfg[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);
   EGLSurface s=EGL14.eglCreatePbufferSurface(d,cfg[0],new int[]{EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE},0);
   if(EGL14.eglMakeCurrent(d,s,s,c)){
    o.put("renderer",GLES20.glGetString(GLES20.GL_RENDERER));o.put("version",GLES20.glGetString(GLES20.GL_VERSION));o.put("extensions",GLES20.glGetString(GLES20.GL_EXTENSIONS));
   }
   EGL14.eglMakeCurrent(d,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
   EGL14.eglDestroySurface(d,s);EGL14.eglDestroyContext(d,c);
  }catch(Exception ignored){}finally{EGL14.eglTerminate(d);}
  return o.toString();
 }
}
