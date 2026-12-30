#include <jni.h>
#include <stddef.h>
extern void *koe_open(const void*,size_t,const void*,size_t,int);
extern void *koe_step(void*,const short*,size_t,size_t*);
extern void koe_free(void*,size_t);
extern void koe_close(void*);
#define JNI(name) Java_labs_almostnormal_koe_Modelo_##name
JNIEXPORT jlong JNICALL JNI(abrir)(JNIEnv *e,jclass cls,jobject a,jobject v,jint lang){
    return (jlong)koe_open((*e)->GetDirectBufferAddress(e,a),(*e)->GetDirectBufferCapacity(e,a),
        (*e)->GetDirectBufferAddress(e,v),(*e)->GetDirectBufferCapacity(e,v),lang);
}
JNIEXPORT jbyteArray JNICALL JNI(procesar)(JNIEnv *e,jclass cls,jlong h,jshortArray pcm,jint count){
    short buf[512];
    if(count<0 || count>512)return NULL;
    if(count)(*e)->GetShortArrayRegion(e,pcm,0,count,buf);
    if((*e)->ExceptionCheck(e))return NULL;
    size_t len=0;
    void *data=koe_step((void*)h,buf,count,&len);
    if(!data)return NULL;
    jbyteArray out=(*e)->NewByteArray(e,len);
    if(out && len)(*e)->SetByteArrayRegion(e,out,0,len,data);
    koe_free(data,len);
    return out;
}
JNIEXPORT void JNICALL JNI(cerrar)(JNIEnv *e,jclass cls,jlong h){
    koe_close((void*)h);
}
extern int koe_detect(const void*,size_t,const void*,size_t,const short*,size_t,_Bool);
JNIEXPORT jint JNICALL JNI(detectar)(JNIEnv *e,jclass cls,jobject a,jobject v,jshortArray pcm,jint count,jboolean extra){
    if(count<=0 || count>(*e)->GetArrayLength(e,pcm))return -1;
    jshort *samples=(*e)->GetShortArrayElements(e,pcm,NULL);
    if(!samples)return -1;
    int result=koe_detect((*e)->GetDirectBufferAddress(e,a),(*e)->GetDirectBufferCapacity(e,a),
        (*e)->GetDirectBufferAddress(e,v),(*e)->GetDirectBufferCapacity(e,v),samples,count,extra);
    (*e)->ReleaseShortArrayElements(e,pcm,samples,JNI_ABORT);
    return result;
}
