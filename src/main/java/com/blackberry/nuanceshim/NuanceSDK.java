package com.blackberry.nuanceshim;
import android.content.res.AssetManager;
public final class NuanceSDK {
 static { System.loadLibrary("native-lib"); nativeInit(); }
 private static native void nativeInit();
 public native long init(AssetManager assets,String files,String backup);
 public native void dispose(long h);
 public native boolean registerLdb(long h,String path);
 public native boolean setLanguage(long h,String[] langs);
 public native String[] getLanguage(long h);
 public native boolean loadKeyboardLayout(long h,boolean physical,String file);
 public native boolean setKeyboardSize(long h,short w,short height);
 public native boolean setContextBuffer(long h,String context);
 public native boolean clear(long h);
 public native boolean setSymbols(long h,String s);
 public native int buildSelectionList(long h);
 public native int getSelectionListSize(long h);
 public native WordInfo getSelectionListWord(long h,int index);
 public native boolean attachDLMFile(long h,String path);
 public native boolean detachDLMFile(long h);
 public native boolean addWord(long h,String word);
 public native boolean deleteDLMWord(long h,String word);
 public native boolean scanBuffer(long h,String text);
 public native int getDLMWordCount(long h,boolean explicit);
 public native String getDLMWord(long h,int index);
 public native boolean setExplicitLearning(long h,boolean enabled);
 private void updateAutoCommittedString(String s){}
}
