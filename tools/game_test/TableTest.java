import com.star4droid.template.game.Tables;

/** Headless checks of the data table parser: quotes, notes, empty cells, inheritance, bad input. */
public class TableTest {
	static int fails, checks;

	static void check(boolean ok, String what) {
		checks++;
		if (!ok) {
			fails++;
			System.out.println("FAIL " + what);
		}
	}

	public static void main(String[] a) {
		String csv = "﻿id, hp ,speed,name,inherits\r\n# a note line\r\ntank,560,6.6,\"Light, fast tank\",\n"
				+ "heavy,1500,,\"The \"\"Mammoth\"\"\",tank\n\nelite,,,,heavy\nloopA,,,,loopB\nloopB,,,,loopA\ntank,1,1,dup,\n,5,5,noname,\nlast,7";
		Tables.Table t = Tables.parse(csv);
		check(t.columns.size() == 5 && t.columns.get(1).equals("hp"), "columns trimmed: " + t.columns);
		check(t.rowNames.size() == 6, "rows (note, blank, duplicate and nameless lines skipped): " + t.rowNames);
		check(t.get("tank", "hp").equals("560"), "plain cell");
		check(t.get("tank", "name").equals("Light, fast tank"), "quoted comma");
		check(t.get("heavy", "name").equals("The \"Mammoth\""), "doubled quote");
		check(t.get("heavy", "speed").equals("6.6"), "empty cell inherited");
		check(t.get("elite", "hp").equals("1500") && t.get("elite", "speed").equals("6.6"), "two levels of inheritance");
		check(t.get("elite", "inherits").equals("heavy"), "the inherits cell itself is not inherited");
		check(t.get("loopA", "hp").equals(""), "inheritance loop ends");
		check(t.get("last", "hp").equals("7") && t.get("last", "speed").equals(""), "short last line without newline");
		check(t.get("nobody", "hp").equals("") && t.get("tank", "nothing").equals("") && t.get(null, null).equals(""), "unknown names give empty text");
		check(t.hasRow("tank") && !t.hasRow("dup") && !t.hasRow(null), "hasRow");
		check(Tables.parse(null).rowNames.isEmpty() && Tables.parse("").columns.isEmpty() && Tables.parse("only,header").rowNames.isEmpty(), "empty inputs");
		check(Tables.parse("id,v\na,\"unclosed").get("a", "v").equals("unclosed"), "unclosed quote does not hang");
		System.out.println(fails == 0 ? "TABLES OK (" + checks + " checks)" : "FAILED " + fails);
		System.exit(fails == 0 ? 0 : 1);
	}
}
