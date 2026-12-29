package com.star4droid.star2d.Helpers;

/** The texts a user types for the manifest of an exported game: which package names Android takes, and how a text is written. Pure Java. */
public final class ManifestValues {
	private ManifestValues(){}

	public static final int OK = 0, NO_DOT = 1, EMPTY_PART = 2, STARTS_WRONG = 3, BAD_CHAR = 4, TOO_LONG = 5;

	/**
	 * What is wrong with a package name. Android refuses an APK whose name breaks one of these rules with "There was a problem parsing
	 * the package": at least two parts with dots between them, each starting with an English letter, then letters, digits and _ only.
	 */
	public static int problem(String name){
		if(name.length() > 200) return TOO_LONG;
		boolean dot = false, front = true;
		for(int i=0;i<name.length();i++){
			char c = name.charAt(i);
			if((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')){ front = false; continue; }
			if(c == '.'){ if(front) return EMPTY_PART; dot = true; front = true; continue; }
			if((c >= '0' && c <= '9') || c == '_'){ if(front) return STARTS_WRONG; continue; }
			return BAD_CHAR;
		}
		if(front) return EMPTY_PART;
		return dot ? OK : NO_DOT;
	}

	/** The nearest name that Android takes: com.project.3dShooter -> com.project.game3dShooter. */
	public static String suggest(String name){
		StringBuilder out = new StringBuilder();
		int parts = 0;
		for(String p : name.trim().split("\\.")){
			StringBuilder b = new StringBuilder();
			for(char c : p.trim().toCharArray()){
				if((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') b.append(c);
				else if((c == ' ' || c == '-') && b.length() > 0) b.append('_');
			}
			while(b.length() > 0 && (b.charAt(0) == '_')) b.deleteCharAt(0);
			while(b.length() > 0 && b.charAt(b.length()-1) == '_') b.deleteCharAt(b.length()-1);
			if(b.length() == 0) continue;
			if(b.length() > 40) b.setLength(40);
			if(b.charAt(0) <= '9') b.insert(0, "game");
			if(parts > 0) out.append('.');
			out.append(b);
			if(++parts == 4) break;
		}
		if(parts == 0) return "com.project.MyGame";
		return parts == 1 ? "com.project."+out : out.toString();
	}

	/** Stands before a text while the manifest is encoded: a private character that no one types. */
	private static final char MARK = '\uE5F3';
	/** Stands for ! meanwhile: the encoder reads a ! anywhere in a text as an instruction ("Jump!" stopped the export). */
	private static final char BANG = '\u007F';

	/**
	 * A text as an attribute of the manifest. The encoder takes 0.1 for a number, true for a yes / no, #fff for a color and @x for a
	 * resource, and Android shows none of them as text, so a mark stands before it until unmark(). Signs of XML are escaped.
	 */
	public static String text(String s){
		StringBuilder b = new StringBuilder().append(MARK);
		for(int i=0;i<s.length();i++){
			char c = s.charAt(i);
			switch(c){
				case '!': b.append(BANG); break;
				case '&': b.append("&amp;"); break;
				case '<': b.append("&lt;"); break;
				case '>': b.append("&gt;"); break;
				case '"': b.append("&quot;"); break;
				case '\'': b.append("&apos;"); break;
				default: b.append(c < ' ' ? ' ' : c);
			}
		}
		return b.toString();
	}

	/** Takes the marks out of the encoded manifest again. Each string only gets one letter shorter in its own place, so nothing else moves. */
	public static void unmark(byte[] d){
		if(int16(d, 0) != 0x0003 || int16(d, 8) != 0x0001) throw new IllegalArgumentException("not an encoded manifest");
		int pool = 8, count = int32(d, pool+8);
		boolean utf8 = (int32(d, pool+16) & 0x100) != 0;
		int offsets = pool + int16(d, pool+2), strings = pool + int32(d, pool+20);
		for(int i=0;i<count;i++){
			int at = strings + int32(d, offsets+i*4);
			if(utf8){
				int chars = d[at] & 0xFF, l1 = 1;
				if((chars & 0x80) != 0){ chars = (chars & 0x7F) << 8 | d[at+1] & 0xFF; l1 = 2; }
				int bytes = d[at+l1] & 0xFF, l2 = 1;
				if((bytes & 0x80) != 0){ bytes = (bytes & 0x7F) << 8 | d[at+l1+1] & 0xFF; l2 = 2; }
				int from = at+l1+l2;
				if(bytes < 3 || (d[from] & 0xFF) != 0xEE || (d[from+1] & 0xFF) != 0x97 || (d[from+2] & 0xFF) != 0xB3) continue;
				System.arraycopy(d, from+3, d, from, bytes-3);
				for(int k=0;k<3;k++) d[from+bytes-3+k] = 0;
				for(int k=0;k<bytes-3;k++) if(d[from+k] == BANG) d[from+k] = '!';
				length8(d, at, l1, chars-1);
				length8(d, at+l1, l2, bytes-3);
			} else {
				int chars = int16(d, at), l = 2;
				if((chars & 0x8000) != 0){ chars = (chars & 0x7FFF) << 16 | int16(d, at+2); l = 4; }
				int from = at+l;
				if(chars < 1 || int16(d, from) != MARK) continue;
				System.arraycopy(d, from+2, d, from, (chars-1)*2);
				for(int k=0;k<chars-1;k++) if(int16(d, from+k*2) == BANG) d[from+k*2] = '!';
				d[from+(chars-1)*2] = 0;
				d[from+(chars-1)*2+1] = 0;
				chars--;
				if(l == 4){ d[at] = (byte)(chars >> 16); d[at+1] = (byte)(chars >> 24 | 0x80); d[at+2] = (byte)chars; d[at+3] = (byte)(chars >> 8); }
				else { d[at] = (byte)chars; d[at+1] = (byte)(chars >> 8); }
			}
		}
	}

	private static void length8(byte[] d, int at, int size, int n){
		if(size == 1) d[at] = (byte)n;
		else { d[at] = (byte)(n >> 8 | 0x80); d[at+1] = (byte)n; }
	}
	private static int int16(byte[] d, int at){ return d[at] & 0xFF | (d[at+1] & 0xFF) << 8; }
	private static int int32(byte[] d, int at){ return int16(d, at) | int16(d, at+2) << 16; }
}
