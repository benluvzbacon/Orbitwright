package dev.orbitwright.jim;

import dev.orbitwright.suit.SuitType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What somebody told JIM.
 *
 * @param suit    the suit that is meant, null when any will do or when it is called by its own name
 * @param name    a name that is not one of the ten: matched against names given on an anvil
 * @param unknown what was said when there is no such suit
 */
public record Order(What what, @Nullable SuitType suit, @Nullable String name, @Nullable String unknown) {
	public enum What { CALL, RETURN, STAND, LIST, HELP, CHAT, BOT, BOT_HOME, REPAIR }

	private static final Pattern JIM = Pattern.compile("^(?:(?:hey|ok|okay|yo|hi|hello)[ ,]+)?jim\\b[\\s.,:;!?-]*(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	private static final Pattern BOT = Pattern.compile("\\b(dum ?[- ]?e|dummy|robots?|bot)\\b"), AWAY = Pattern.compile("\\b(home|away|back|stay|stop|wait|park|dock|charge|recharge|rest|sleep|dismiss)\\b");
	private static final Pattern REPAIR = Pattern.compile("\\b(repair|fix|mend|patch (it |me |this )?up|weld)\\b");
	private static final Pattern RETURN = Pattern.compile("\\b(send (it|the suit|this|my suit|the armou?r)?\\s*(back|home|away)|return|dismiss|go home|put (it|the suit|this) (back|away)|store|take (it|this|the suit) (off|back|away)|suit off|stand down)\\b");
	private static final Pattern STAND = Pattern.compile("\\b(sentry( mode)?|stand guard|stand by|stand here|stay here|wait here|open (up|the suit|it)|let me out|get me out|step out|climb out)\\b");
	private static final Pattern CALL = Pattern.compile("\\b(call|summon|bring|get|send|deploy|fetch|launch|activate|i need|i want|give me|suit me up|suit up|prepare|prep|initiate)\\b(.*)$");
	private static final Pattern LIST = Pattern.compile("\\b(status|list|report|suits|inventory|what do (we|i) have|which|where)\\b");
	private static final Pattern NUMBER = Pattern.compile("\\b(?:mark|mk|number|no|suit|m)?[ .-]*(\\d{1,3})\\b");
	private static final String FILLER = "\\b(me|my|the|a|an|please|now|over|here|down|in|suit|suits|armou?r|to|of|for|up|jim|new|some)\\b";
	/**
	 * Other names the suits go by. Both lists are gone through from the front, so what contains another entry comes first:
	 * a Map.of would be in a different order each time the game starts.
	 */
	private static final List<Map.Entry<String, SuitType>> NAMES = List.of(Map.entry("mammoth", SuitType.MK_44), Map.entry("heavy( frame)?", SuitType.MK_44), Map.entry("big one", SuitType.MK_44),
			Map.entry("autonomous", SuitType.MK_42), Map.entry("modular", SuitType.MK_42), Map.entry("suitcase", SuitType.MK_5), Map.entry("briefcase", SuitType.MK_5), Map.entry("case", SuitType.MK_5),
			Map.entry("ultimate", SuitType.MK_85), Map.entry("flagship", SuitType.MK_85), Map.entry("liquid", SuitType.MK_100), Map.entry("hundred", SuitType.MK_100), Map.entry("nanotech", SuitType.MK_50), Map.entry("nano", SuitType.MK_50),
			Map.entry("prototype", SuitType.MK_1), Map.entry("scrap", SuitType.MK_1));

	private static final List<Map.Entry<String, String>> WORDS = List.of(Map.entry("forty[ -]two", "42"), Map.entry("forty[ -]three", "43"), Map.entry("forty[ -]four", "44"), Map.entry("fifty", "50"), Map.entry("eighty[ -]five", "85"),
			Map.entry("(?<=(mark|mk|number|suit) )one", "1"), Map.entry("two", "2"), Map.entry("three", "3"), Map.entry("four", "4"), Map.entry("five", "5"));

	/** Null when JIM was not addressed. */
	@Nullable
	public static Order parse(String message) {
		Matcher m = JIM.matcher(message.strip());
		if (!m.matches()) return null;
		String s = m.group(1).toLowerCase(Locale.ROOT).replaceAll("[\"“”.,!?;:()]", " ").replaceAll("\\s+", " ").strip();
		if (s.isEmpty()) return new Order(What.CHAT, null, null, null);
		if (s.matches("(help|commands|what can you do).*")) return new Order(What.HELP, null, null, null);
		if (BOT.matcher(s).find()) return new Order(AWAY.matcher(s).find() ? What.BOT_HOME : REPAIR.matcher(s).find() ? What.REPAIR : What.BOT, null, null, null);
		if (REPAIR.matcher(s).find()) return new Order(What.REPAIR, null, null, null);
		if (STAND.matcher(s).find()) return new Order(What.STAND, null, null, null);
		if (RETURN.matcher(s).find()) return new Order(What.RETURN, null, null, null);
		Matcher c = CALL.matcher(s);
		if (c.find()) return call(c.group(2).strip());
		if (LIST.matcher(s).find()) return new Order(What.LIST, null, null, null);
		// "Jim, MK 42"
		Order bare = s.matches("(the )?(mark|mk|m|number)\\W?\\w.*|\\d{1,2}|(the )?mammoth( please)?") ? call(s) : null;
		return bare != null && bare.suit != null ? bare : new Order(What.CHAT, null, null, null);
	}

	public static Order call(@Nullable SuitType suit) {
		return new Order(What.CALL, suit, null, null);
	}

	private static Order call(String what) {
		for (Map.Entry<String, SuitType> e : NAMES) if (Pattern.compile("\\b" + e.getKey() + "\\b").matcher(what).find()) return call(e.getValue());
		for (Map.Entry<String, String> e : WORDS) what = what.replaceAll("\\b" + e.getKey() + "\\b", e.getValue());
		String rest = what.replaceAll(FILLER, " ").replaceAll("\\s+", " ").strip();
		if (rest.isEmpty() || List.of("any", "anything", "one", "best", "back up", "backup", "help").contains(rest)) return call((SuitType) null);
		Matcher m = NUMBER.matcher(rest);
		while (m.find()) {
			SuitType t = numbered(m.group(1));
			if (t != null) return call(t);
			return new Order(What.CALL, null, rest, "MK " + m.group(1));
		}
		return new Order(What.CALL, null, rest, null);
	}

	@Nullable
	private static SuitType numbered(String n) {
		for (SuitType t : SuitType.values()) if (t.number.equals(n.replaceFirst("^0+(?=\\d)", ""))) return t;
		return null;
	}

	public boolean fits(SuitType type, String given) {
		if (suit != null) return suit == type;
		return name == null || !given.isEmpty() && given.toLowerCase(Locale.ROOT).contains(name);
	}
}
