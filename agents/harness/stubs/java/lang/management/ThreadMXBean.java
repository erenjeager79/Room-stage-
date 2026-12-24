package java.lang.management;
/** COMPILE-ONLY STUB for javac 8 + android.jar. Never loaded at run time. */
public interface ThreadMXBean {
  long[] getAllThreadIds();
  long getThreadCpuTime(long id);
  long getThreadUserTime(long id);
  boolean isThreadCpuTimeSupported();
  boolean isThreadCpuTimeEnabled();
  int getThreadCount();
}
