package com.star4droid.template.net;

/** Test stand-in of the network: one "phone" per class loader; sent messages wait in {@link #out} for the test to carry. */
public final class Net {
	public static boolean online, host;
	public static int id = 1;
	/** {to (0 = all, -1 = host), name, data} */
	public static final java.util.ArrayList<Object[]> out = new java.util.ArrayList<Object[]>();

	public static boolean isOnline() { return online; }
	public static boolean isHost() { return host; }
	public static int myId() { return id; }
	public static void sendToAll(String name, Object data) { out.add(new Object[]{0, name, String.valueOf(data)}); }
	public static void sendToHost(String name, Object data) { out.add(new Object[]{-1, name, String.valueOf(data)}); }
	public static void sendTo(int player, String name, Object data) { out.add(new Object[]{player, name, String.valueOf(data)}); }
}
