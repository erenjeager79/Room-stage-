package com.sun.management;
/** COMPILE-ONLY STUB for javac 8 + android.jar. Never loaded at run time. */
public interface ThreadMXBean extends java.lang.management.ThreadMXBean {
  long getThreadAllocatedBytes(long id);
  boolean isThreadAllocatedMemorySupported();
  boolean isThreadAllocatedMemoryEnabled();
  void setThreadAllocatedMemoryEnabled(boolean enable);
}
