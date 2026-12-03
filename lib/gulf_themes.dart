import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

const String kRuknAppVersion = '2.5.4';

class GulfThemeData {
  final int id;
  final String name;
  final String subtitle;
  final Color primary;
  final Color primaryDark;
  final Color accent;
  final Color bgLight;
  final Color cardLight;
  final Color paperLight;
  final Color textMainLight;
  final Color textSubLight;
  final Color borderLight;

  const GulfThemeData({
    required this.id,
    required this.name,
    required this.subtitle,
    required this.primary,
    required this.primaryDark,
    required this.accent,
    required this.bgLight,
    required this.cardLight,
    required this.paperLight,
    required this.textMainLight,
    required this.textSubLight,
    required this.borderLight,
  });

  // ألوان الوضع الليلي: لمسة لونية هادئة 6-7% من هوية كل ثيم فوق الفحمي العميق لحفظ الهوية وراحة العين
  Color bg(bool isDark) => isDark
      ? Color.lerp(const Color(0xFF13161B), primary, 0.06)!
      : bgLight;
  Color card(bool isDark) => isDark
      ? Color.lerp(const Color(0xFF1B1F27), primary, 0.07)!
      : cardLight;
  Color paper(bool isDark) => isDark
      ? Color.lerp(const Color(0xFF171B22), primary, 0.06)!
      : paperLight;
  Color textMain(bool isDark) => isDark ? const Color(0xFFE2DDD2) : textMainLight;
  Color textSub(bool isDark) => isDark ? const Color(0xFFACA699) : textSubLight;

  // يفتّح اللون ضمن نفس الدرجة اللونية حتى يبلغ تبايناً كافياً على بطاقة الوضع الليلي دون تشبّع مزعج للعين.
  Color _liftOnDark(Color c, double minRatio, {double maxSat = 0.65}) {
    final backL = card(true).computeLuminance();
    double ratio(Color x) => (x.computeLuminance() + 0.05) / (backL + 0.05);
    final hsl0 = HSLColor.fromColor(c);
    final hsl = hsl0.saturation > maxSat ? hsl0.withSaturation(maxSat) : hsl0;
    var light = hsl.lightness;
    var out = hsl.toColor();
    while (ratio(out) < minRatio && light < 0.90) {
      light += 0.01;
      out = hsl.withLightness(light).toColor();
    }
    return out;
  }

  // لون التمييز المقروء للنصوص والأيقونات على الخلفيات الفاتحة والداكنة
  Color accentInk(bool isDark, {double minRatio = 3.5}) {
    if (isDark) return _liftOnDark(accent, 6.2, maxSat: 0.72);
    final backL = bgLight.computeLuminance();
    double ratio(Color c) {
      final l = c.computeLuminance();
      final hi = l > backL ? l : backL;
      final lo = l > backL ? backL : l;
      return (hi + 0.05) / (lo + 0.05);
    }
    final hsl = HSLColor.fromColor(accent);
    var light = hsl.lightness;
    var out = accent;
    while (ratio(out) < minRatio && light > 0.05) {
      light -= 0.01;
      out = hsl.withLightness(light).toColor();
    }
    return out;
  }

  // لون الحبر الأساسي: يحفظ هوية اللون الرئيسي في الوضع الليلي (أخضر/أزرق/عنابي/نحاسي...) بدل تحويله لرمادي باهت
  Color primaryInk(bool isDark, {double minRatio = 5.0}) {
    if (!isDark) return primary;
    final hsl = HSLColor.fromColor(primary);
    if (hsl.saturation < 0.12) {
      // للثيمات الكربونية المحايدة (مثل الإماراتي) نبرز البلاتيني اللؤلؤي
      return _liftOnDark(accent, 6.2, maxSat: 0.25);
    }
    return _liftOnDark(primary, minRatio, maxSat: 0.58);
  }

  Color border(bool isDark) =>
      isDark ? accent.withOpacity(0.26) : borderLight;
}

class RuknFontOption {
  final String id;
  final String name;
  final String family;
  final String category;
  final List<String> fontFamilyFallback;

  const RuknFontOption({
    required this.id,
    required this.name,
    required this.family,
    required this.category,
    this.fontFamilyFallback = const [],
  });
}


class EditorToolDefinition {
  final String id;
  final String label;
  final IconData icon;
  final bool defaultVisible;

  const EditorToolDefinition({
    required this.id,
    required this.label,
    required this.icon,
    this.defaultVisible = true,
  });
}

class GulfThemes {
  static const List<GulfThemeData> allThemes = [
    // 0: السعودي الملكي
    GulfThemeData(
      id: 0,
      name: 'السعودي الملكي',
      subtitle: 'أخضر سلمان الفاخر مع الذهب الملكي',
      primary: Color(0xFF0F5132),
      primaryDark: Color(0xFF072B1A),
      accent: Color(0xFFD4AF37),
      bgLight: Color(0xFFEDEBE2),
      cardLight: Color(0xFFF8F6EE),
      paperLight: Color(0xFFFAF9F3),
      textMainLight: Color(0xFF19261E),
      textSubLight: Color(0xFF47574C),
      borderLight: Color(0xFFD4CFC0),
    ),
    // 1: العنابي القطري
    GulfThemeData(
      id: 1,
      name: 'العنابي القطري',
      subtitle: 'عنابي الأدعم الفخم مع اللمسة الذهبية',
      primary: Color(0xFF7A122E),
      primaryDark: Color(0xFF4A081A),
      accent: Color(0xFFD4AF37),
      bgLight: Color(0xFFEFE7E8),
      cardLight: Color(0xFFFAF6F6),
      paperLight: Color(0xFFFCF9F9),
      textMainLight: Color(0xFF2A161C),
      textSubLight: Color(0xFF5E434B),
      borderLight: Color(0xFFDBCACE),
    ),
    // 2: الإماراتي الفاخر
    GulfThemeData(
      id: 2,
      name: 'الإماراتي الفاخر',
      subtitle: 'تيتانيوم كربوني رصين مع الفضة اللؤلؤية',
      primary: Color(0xFF2D333E),
      primaryDark: Color(0xFF13161C),
      accent: Color(0xFFC9D1DC),
      bgLight: Color(0xFFE7E9EE),
      cardLight: Color(0xFFF7F8FA),
      paperLight: Color(0xFFFAFBFD),
      textMainLight: Color(0xFF1A1D24),
      textSubLight: Color(0xFF4C535F),
      borderLight: Color(0xFFCFD4DC),
    ),
    // 3: الأزرق الكويتي
    GulfThemeData(
      id: 3,
      name: 'الأزرق الكويتي',
      subtitle: 'أزرق الخليج العميق المشرق مع لمسة فضية',
      primary: Color(0xFF1E4D7B),
      primaryDark: Color(0xFF102D4A),
      accent: Color(0xFFCCD6E2),
      bgLight: Color(0xFFE7ECF2),
      cardLight: Color(0xFFF6F9FC),
      paperLight: Color(0xFFFAFBFD),
      textMainLight: Color(0xFF172636),
      textSubLight: Color(0xFF42586E),
      borderLight: Color(0xFFC9D6E4),
    ),
    // 4: العُماني السلطاني
    GulfThemeData(
      id: 4,
      name: 'العُماني السلطاني',
      subtitle: 'أحمر راية السلطنة الوقور مع فضة هادئة',
      primary: Color(0xFF962027),
      primaryDark: Color(0xFF621116),
      accent: Color(0xFFCFD4DC),
      bgLight: Color(0xFFF0EDEB),
      cardLight: Color(0xFFFAF8F7),
      paperLight: Color(0xFFFDFCFB),
      textMainLight: Color(0xFF281415),
      textSubLight: Color(0xFF5E4648),
      borderLight: Color(0xFFDDD3D1),
    ),
    // 5: البحريني اللؤلؤي
    GulfThemeData(
      id: 5,
      name: 'البحريني اللؤلؤي',
      subtitle: 'ياقوتي بحريني مريح مع بريق اللؤلؤ الدافئ',
      primary: Color(0xFF882438),
      primaryDark: Color(0xFF551321),
      accent: Color(0xFFDFC798),
      bgLight: Color(0xFFEFE8E6),
      cardLight: Color(0xFFFAF6F5),
      paperLight: Color(0xFFFDFBFA),
      textMainLight: Color(0xFF2B1419),
      textSubLight: Color(0xFF63444B),
      borderLight: Color(0xFFDECED0),
    ),
    // 6: رمل وقهوة
    GulfThemeData(
      id: 6,
      name: 'رمل وقهوة',
      subtitle: 'رمال نجد الدافئة وقهوة عربية داكنة بلمسة ذهبية',
      primary: Color(0xFF5C4033),
      primaryDark: Color(0xFF3A281F),
      accent: Color(0xFFD6AE52),
      bgLight: Color(0xFFEFE6D6),
      cardLight: Color(0xFFFAF5EA),
      paperLight: Color(0xFFFCF9F2),
      textMainLight: Color(0xFF291C13),
      textSubLight: Color(0xFF614C3C),
      borderLight: Color(0xFFDACAAD),
    ),
    // 7: الليلي الماسي
    GulfThemeData(
      id: 7,
      name: 'الليلي الماسي',
      subtitle: 'كحلي ياقوتي ملكي مع بريق الألماس والذهب',
      primary: Color(0xFF172B4D),
      primaryDark: Color(0xFF0A162B),
      accent: Color(0xFFE5BE5C),
      bgLight: Color(0xFFE7ECF3),
      cardLight: Color(0xFFF6F8FB),
      paperLight: Color(0xFFFAFBFE),
      textMainLight: Color(0xFF141F33),
      textSubLight: Color(0xFF455269),
      borderLight: Color(0xFFCCD5E3),
    ),
    // 8: لافندر أميري
    GulfThemeData(
      id: 8,
      name: 'لافندر أميري',
      subtitle: 'لافندر ملكي عميق متباين مع فضة لافندرية',
      primary: Color(0xFF5B4B8A),
      primaryDark: Color(0xFF392E5C),
      accent: Color(0xFFD6D0E8),
      bgLight: Color(0xFFEEEBF4),
      cardLight: Color(0xFFF9F7FC),
      paperLight: Color(0xFFFCFBFD),
      textMainLight: Color(0xFF211B33),
      textSubLight: Color(0xFF534B69),
      borderLight: Color(0xFFD7D1E6),
    ),
    // 9: حرير فيروزي
    GulfThemeData(
      id: 9,
      name: 'حرير فيروزي',
      subtitle: 'فيروزي هادئ مشبع كالحرير مع لمسة شمبانيا',
      primary: Color(0xFF116266),
      primaryDark: Color(0xFF0A4042),
      accent: Color(0xFFDFCFAF),
      bgLight: Color(0xFFE6F0EF),
      cardLight: Color(0xFFF5FAFA),
      paperLight: Color(0xFFFAFDFD),
      textMainLight: Color(0xFF102B2B),
      textSubLight: Color(0xFF3F5C5B),
      borderLight: Color(0xFFC7DDDB),
    ),
    // 10: مخملي أرجواني
    GulfThemeData(
      id: 10,
      name: 'مخملي أرجواني',
      subtitle: 'أرجواني مخملي رصين مع وردي عتيق ناعم',
      primary: Color(0xFF682E5D),
      primaryDark: Color(0xFF40183A),
      accent: Color(0xFFE2C8D6),
      bgLight: Color(0xFFF1EAEF),
      cardLight: Color(0xFFFAF6F9),
      paperLight: Color(0xFFFDFBFC),
      textMainLight: Color(0xFF2C1626),
      textSubLight: Color(0xFF614559),
      borderLight: Color(0xFFDFCDD8),
    ),
    // 11: عقيق يماني
    GulfThemeData(
      id: 11,
      name: 'عقيق يماني',
      subtitle: 'عقيق يماني مشبع على عاج دافئ مع فضة مصقولة',
      primary: Color(0xFF682320),
      primaryDark: Color(0xFF3B110F),
      accent: Color(0xFFD6CFC9),
      bgLight: Color(0xFFF1ECE7),
      cardLight: Color(0xFFFAF8F5),
      paperLight: Color(0xFFFDFCFB),
      textMainLight: Color(0xFF241514),
      textSubLight: Color(0xFF5B4B47),
      borderLight: Color(0xFFDDD4CD),
    ),
    // 12: مِداد الصباح
    GulfThemeData(
      id: 12,
      name: 'مِداد الصباح',
      subtitle: 'حبر نيلي صافي مع ورق ناصع مريح للقراءة الطويلة',
      primary: Color(0xFF163E6C),
      primaryDark: Color(0xFF0C2544),
      accent: Color(0xFFE5A836),
      bgLight: Color(0xFFE4EAF2),
      cardLight: Color(0xFFFFFFFF),
      paperLight: Color(0xFFFFFFFF),
      textMainLight: Color(0xFF111827),
      textSubLight: Color(0xFF475569),
      borderLight: Color(0xFFC7D3E3),
    ),
    // 13: السماوي العربي
    GulfThemeData(
      id: 13,
      name: 'السماوي العربي',
      subtitle: 'أزرق سماوي هادئ يبعث على السكينة وراحة العين',
      primary: Color(0xFF2A628F),
      primaryDark: Color(0xFF183D5D),
      accent: Color(0xFFA8D5F2),
      bgLight: Color(0xFFE7F0F6),
      cardLight: Color(0xFFF5F9FC),
      paperLight: Color(0xFFFAFCFE),
      textMainLight: Color(0xFF152536),
      textSubLight: Color(0xFF47627D),
      borderLight: Color(0xFFC8DBE9),
    ),
    // 14: غصن الزيتون الملكي
    GulfThemeData(
      id: 14,
      name: 'غصن الزيتون الملكي',
      subtitle: 'أخضر زيتوني عسكري راقٍ مع نحاس عتيق مريح للعين',
      primary: Color(0xFF3B5035),
      primaryDark: Color(0xFF22301E),
      accent: Color(0xFFE0BC68),
      bgLight: Color(0xFFE8EBE3),
      cardLight: Color(0xFFF7F9F4),
      paperLight: Color(0xFFFBFCF9),
      textMainLight: Color(0xFF1A2417),
      textSubLight: Color(0xFF4E5D49),
      borderLight: Color(0xFFCBD4C4),
    ),
  ];

  static const List<RuknFontOption> allFonts = [
    RuknFontOption(
      id: 'Tajawal',
      name: 'خط تجوال (الافتراضي الأنيق)',
      family: 'Tajawal',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'Cairo',
      name: 'خط القاهرة (واضح ورسمي)',
      family: 'Cairo',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'Almarai',
      name: 'خط المراعي (سلس ومريح للعين)',
      family: 'Almarai',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'Readex Pro',
      name: 'خط ريدكس برو (حداثة ودقة)',
      family: 'ReadexPro',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'IBM Plex Sans Arabic',
      name: 'خط آي بي إم العربي (تقني فاخر)',
      family: 'IBMPlexSansArabic',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'Noto Sans Arabic',
      name: 'خط نوتو سانس (متوازن وشامل)',
      family: 'NotoSansArabic',
      category: 'عصري يومي',
    ),
    RuknFontOption(
      id: 'SegoeUICompat',
      name: 'خط سيجوي (هندسي عصري متناسق)',
      family: 'SegoeUICompat',
      category: 'عصري يومي',
      fontFamilyFallback: ['IBMPlexSansArabic', 'sans-serif'],
    ),
    RuknFontOption(
      id: 'ArialCompat',
      name: 'خط آريال (تحريري كلاسيكي واضح)',
      family: 'ArialCompat',
      category: 'عصري يومي',
      fontFamilyFallback: ['NotoSansArabic', 'sans-serif'],
    ),
    RuknFontOption(
      id: 'Amiri',
      name: 'الخط الأميري (نسخ تراثي للشعر والأدب)',
      family: 'Amiri',
      category: 'أدبي وتراثي',
    ),
    RuknFontOption(
      id: 'Scheherazade New',
      name: 'خط شهرزاد (نسخ كلاسيكي أصيل)',
      family: 'ScheherazadeNew',
      category: 'أدبي وتراثي',
    ),
    RuknFontOption(
      id: 'Noto Naskh Arabic',
      name: 'خط نوتو نسخ (قراءة مطولة مريحة)',
      family: 'NotoNaskhArabic',
      category: 'أدبي وتراثي',
    ),
    RuknFontOption(
      id: 'DroidArabicNaskh',
      name: 'خط درويد نسخ (نسخ رقمي مقروء)',
      family: 'DroidArabicNaskh',
      category: 'أدبي وتراثي',
      fontFamilyFallback: ['NotoNaskhArabic', 'serif'],
    ),
    RuknFontOption(
      id: 'Playpen Sans Arabic',
      name: 'خط بلاي بين (يدوي ناعم مقروء للخواطر)',
      family: 'PlaypenSansArabic',
      category: 'يدوي ناعم',
    ),
    RuknFontOption(
      id: 'Aref Ruqaa',
      name: 'خط عارف رقعة (ديواني فخم للعناوين)',
      family: 'ArefRuqaa',
      category: 'ديواني وفني',
    ),
    RuknFontOption(
      id: 'Reem Kufi',
      name: 'خط ريم كوفي (كوفي هندسي عريق)',
      family: 'ReemKufi',
      category: 'ديواني وفني',
    ),
    RuknFontOption(
      id: 'DroidArabicKufi',
      name: 'خط درويد كوفي (كوفي متوازن للعناوين)',
      family: 'DroidArabicKufi',
      category: 'ديواني وفني',
      fontFamilyFallback: ['ReemKufi', 'sans-serif'],
    ),
  ];

  static const List<EditorToolDefinition> allEditorTools = [
    EditorToolDefinition(id: 'undo', label: 'تراجع', icon: Icons.undo_rounded),
    EditorToolDefinition(id: 'redo', label: 'إعادة', icon: Icons.redo_rounded),
    EditorToolDefinition(id: 'copy', label: 'نسخ', icon: Icons.copy_rounded),
    EditorToolDefinition(id: 'paste', label: 'لصق', icon: Icons.content_paste_rounded),
    EditorToolDefinition(id: 'select_all', label: 'تحديد الكل', icon: Icons.select_all_rounded),
    EditorToolDefinition(id: 'smart_calc', label: 'جمع الأرقام', icon: Icons.functions_rounded),
    EditorToolDefinition(id: 'auto_format', label: 'تنسيق تلقائي', icon: Icons.auto_fix_high_rounded),
    EditorToolDefinition(id: 'signature', label: 'التوقيع', icon: Icons.draw_rounded),
    EditorToolDefinition(id: 'num_convert', label: 'أرقام عربية / إنجليزية', icon: Icons.pin_rounded),
    EditorToolDefinition(id: 'checklist', label: 'مربع مهمة', icon: Icons.check_box_outlined),
    EditorToolDefinition(id: 'cut', label: 'قص', icon: Icons.content_cut_rounded),
    EditorToolDefinition(id: 'select_up', label: 'تحديد للأعلى', icon: Icons.vertical_align_top_rounded),
    EditorToolDefinition(id: 'select_down', label: 'تحديد للأسفل', icon: Icons.vertical_align_bottom_rounded),
    EditorToolDefinition(id: 'datetime', label: 'التاريخ والوقت', icon: Icons.calendar_month_rounded),
    EditorToolDefinition(id: 'find_replace', label: 'بحث واستبدال', icon: Icons.find_replace_rounded),
    EditorToolDefinition(id: 'tts_listen', label: 'استمع إلى النص', icon: Icons.volume_up_rounded),
    EditorToolDefinition(id: 'numbered_list', label: 'تعداد رقمي', icon: Icons.format_list_numbered_rtl_rounded),
    EditorToolDefinition(id: 'bullet_list', label: 'تعداد نقطي', icon: Icons.format_list_bulleted_rounded),
    EditorToolDefinition(id: 'divider', label: 'فاصل سطري', icon: Icons.horizontal_rule_rounded),
    EditorToolDefinition(id: 'search', label: 'بحث داخل الملف', icon: Icons.search_rounded),
    EditorToolDefinition(id: 'share_card', label: 'بطاقة اقتباس', icon: Icons.auto_awesome_outlined),
    EditorToolDefinition(id: 'clear_all', label: 'تفريغ النص', icon: Icons.delete_sweep_outlined),
  ];

  /// الأدوات الظاهرة افتراضياً في شريط التحرير؛ البقية تُضاف من التخصيص.
  static const Set<String> defaultVisibleToolIds = {
    'undo',
    'redo',
    'copy',
    'paste',
    'select_all',
    'smart_calc',
    'auto_format',
    'signature',
  };

  static Set<String> get defaultHiddenToolIds => allEditorTools
      .map((e) => e.id)
      .where((id) => !defaultVisibleToolIds.contains(id))
      .toSet();

  static const List<String> defaultUserCategories = [
    'عمل والتزامات',
    'شعر وخواطر',
    'مقاضي ومهام',
    'خاص',
  ];
}

class AppSettingsController extends ChangeNotifier {
  int _themeIndex = 0;
  bool _isDarkMode = false;
  String _fontFamily = 'Tajawal';
  double _baseFontSize = 18.0;
  double _lineHeight = 1.45;
  double _uiScale = 1.0;

  String _userName = '';
  String _headerSubtitle = 'مفكرتي اليومية وملاذي الآمن للنصوص والأفكار';
  String _signatureText = '';

  bool _showHijriDateInHeader = true;
  bool _keepScreenOn = true;
  bool _toolbarShowIconsOnly = false;
  bool _isSimpleUi = true;


  List<String> _toolbarOrder =
      GulfThemes.allEditorTools.map((e) => e.id).toList();
  Set<String> _hiddenTools = GulfThemes.defaultHiddenToolIds;
  List<String> _customCategories = List<String>.from(GulfThemes.defaultUserCategories);

  int get themeIndex => _themeIndex;
  bool get isDarkMode => _isDarkMode;
  String get fontFamily => _fontFamily;
  double get baseFontSize => _baseFontSize;
  double get lineHeight => _lineHeight;
  double get uiScale => _uiScale;

  /// معايرة الحجم البصري: كل الخطوط المعتمدة الآن بحجم بصري متقارب، فلا حاجة لمعامل خاص.
  double get fontOpticalScale => 1.0;

  /// مجموع تكبير نصوص الواجهة (تكبير المستخدم × معايرة الخط).
  double get uiTextScale => _uiScale * fontOpticalScale;

  // Fixed prefix "رُكن" only as requested
  String get titlePrefix => 'رُكن';
  String get userName => _userName;
  String get headerSubtitle => _headerSubtitle;
  String get signatureText => _signatureText;

  bool get showHijriDateInHeader => _showHijriDateInHeader;
  bool get keepScreenOn => _keepScreenOn;
  bool get toolbarShowIconsOnly => _toolbarShowIconsOnly;
  bool get isSimpleUi => _isSimpleUi;


  List<String> get customCategories => List.unmodifiable(_customCategories);

  GulfThemeData get theme =>
      GulfThemes.allThemes[_themeIndex.clamp(0, GulfThemes.allThemes.length - 1)];

  RuknFontOption get font => GulfThemes.allFonts.firstWhere(
        (f) => f.family == _fontFamily,
        orElse: () => GulfThemes.allFonts.first,
      );

  Color get bgColor => theme.bg(_isDarkMode);
  Color get cardColor => theme.card(_isDarkMode);
  Color get paperColor => theme.paper(_isDarkMode);
  Color get textMainColor => theme.textMain(_isDarkMode);
  Color get textSubColor => theme.textSub(_isDarkMode);
  Color get borderColor => theme.border(_isDarkMode);
  Color get primaryColor => theme.primary;
  Color get primaryInkColor => theme.primaryInk(_isDarkMode);
  Color get primaryDarkColor => theme.primaryDark;
  Color get accentColor => theme.accent;
  // أيقونات ذهبية على سطح فاتح (3.5:1) ونصوص ذهبية على سطح فاتح (4.5:1)
  Color get accentInkColor => theme.accentInk(_isDarkMode);
  Color get accentInkTextColor => theme.accentInk(_isDarkMode, minRatio: 4.5);

  String get fullHeaderTitle {
    final cleanName = _userName.trim();
    if (cleanName.isEmpty) {
      return 'رُكن خاص';
    }
    if (cleanName.startsWith('رُكن') || cleanName.startsWith('ركن')) {
      return cleanName;
    }
    return 'رُكن $cleanName';
  }

  List<EditorToolDefinition> get orderedAllTools {
    final map = {for (final t in GulfThemes.allEditorTools) t.id: t};
    final result = <EditorToolDefinition>[];
    for (final id in _toolbarOrder) {
      if (map.containsKey(id)) {
        result.add(map.remove(id)!);
      }
    }
    result.addAll(map.values);
    return result;
  }

  List<EditorToolDefinition> get visibleEditorTools {
    return orderedAllTools.where((t) => !_hiddenTools.contains(t.id)).toList();
  }

  bool isToolVisible(String id) => !_hiddenTools.contains(id);

  Future<void> loadSettings() async {
    final prefs = await SharedPreferences.getInstance();
    _themeIndex = (prefs.getInt('rukn_theme_index') ?? 0).clamp(0, GulfThemes.allThemes.length - 1);
    _isDarkMode = prefs.getBool('rukn_dark_mode') ?? false;
    _fontFamily = prefs.getString('rukn_font_family') ?? 'Tajawal';
    // خط لطيف (Lateef) أُزيل: من كان يختاره ينتقل إلى الخط البديل المعتمد دون فقد أي إعداد آخر.
    if (_fontFamily == 'Lateef') {
      _fontFamily = 'PlaypenSansArabic';
      await prefs.setString('rukn_font_family', _fontFamily);
    }
    if (!GulfThemes.allFonts.any((f) => f.family == _fontFamily)) {
      _fontFamily = 'Tajawal';
    }
    _baseFontSize = prefs.getDouble('rukn_base_font_size') ?? 18.0;
    _lineHeight = (prefs.getDouble('rukn_line_height') ?? 1.45).clamp(0.80, 1.80);
    _uiScale = (prefs.getDouble('rukn_ui_scale') ?? 1.0).clamp(0.85, 1.35);

    _userName = prefs.getString('rukn_user_name') ?? '';
    _headerSubtitle = prefs.getString('rukn_header_subtitle') ??
        'مفكرتي اليومية وملاذي الآمن للنصوص والأفكار';
    _signatureText = prefs.getString('rukn_signature_text') ?? '';

    _showHijriDateInHeader = prefs.getBool('rukn_show_hijri') ?? true;
    _keepScreenOn = prefs.getBool('rukn_keep_screen_on') ?? true;
    _toolbarShowIconsOnly = prefs.getBool('rukn_toolbar_icons_only') ?? false;
    _isSimpleUi = prefs.getBool('rukn_simple_ui_mode') ?? true;


    final savedOrder = prefs.getStringList('rukn_toolbar_order');
    if (savedOrder != null && savedOrder.isNotEmpty) {
      _toolbarOrder = savedOrder;
    }

    final savedHidden = prefs.getStringList('rukn_hidden_tools');
    if (savedHidden != null) {
      _hiddenTools = savedHidden.toSet();
    }
    // أداة جديدة لم تكن موجودة وقت حفظ تخصيص المستخدم: تبقى مخفية حتى يضيفها بنفسه
    if (savedOrder != null && savedOrder.isNotEmpty) {
      for (final id in GulfThemes.defaultHiddenToolIds) {
        if (!savedOrder.contains(id)) _hiddenTools.add(id);
      }
    }

    final savedCatsJson = prefs.getString('rukn_custom_categories_v2');
    if (savedCatsJson != null && savedCatsJson.isNotEmpty) {
      try {
        final decoded = (jsonDecode(savedCatsJson) as List).cast<String>();
        if (decoded.isNotEmpty) {
          _customCategories = decoded;
        }
      } catch (_) {}
    }

    notifyListeners();
  }

  Future<void> setThemeIndex(int index) async {
    _themeIndex = index.clamp(0, GulfThemes.allThemes.length - 1);
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setInt('rukn_theme_index', _themeIndex);
  }

  Future<void> setDarkMode(bool value) async {
    _isDarkMode = value;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('rukn_dark_mode', _isDarkMode);
  }

  Future<void> setFontFamily(String family) async {
    _fontFamily = family;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('rukn_font_family', _fontFamily);
  }

  Future<void> setBaseFontSize(double size) async {
    _baseFontSize = size.clamp(12.0, 34.0);
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setDouble('rukn_base_font_size', _baseFontSize);
  }

  Future<void> setLineHeight(double value) async {
    _lineHeight = value.clamp(0.80, 1.80);
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setDouble('rukn_line_height', _lineHeight);
  }

  Future<void> setUiScale(double value) async {
    _uiScale = value.clamp(0.85, 1.35);
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setDouble('rukn_ui_scale', _uiScale);
  }


  Future<void> setUserName(String value) async {
    _userName = value.trim();
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('rukn_user_name', _userName);
  }

  Future<void> setHeaderSubtitle(String value) async {
    _headerSubtitle = value.trim().isEmpty
        ? 'مفكرتي اليومية وملاذي الآمن للنصوص والأفكار'
        : value.trim();
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('rukn_header_subtitle', _headerSubtitle);
  }

  Future<void> setSignatureText(String value) async {
    _signatureText = value.trim();
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('rukn_signature_text', _signatureText);
  }

  Future<void> updatePersonalIdentity({
    String? prefix,
    required String userName,
    required String subtitle,
    required String signature,
  }) async {
    _userName = userName.trim();
    _headerSubtitle = subtitle.trim().isEmpty
        ? 'مفكرتي اليومية وملاذي الآمن للنصوص والأفكار'
        : subtitle.trim();
    _signatureText = signature.trim();
    notifyListeners();

    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('rukn_user_name', _userName);
    await prefs.setString('rukn_header_subtitle', _headerSubtitle);
    await prefs.setString('rukn_signature_text', _signatureText);
  }

  Future<void> setShowHijriDateInHeader(bool value) async {
    _showHijriDateInHeader = value;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('rukn_show_hijri', _showHijriDateInHeader);
  }

  Future<void> setKeepScreenOn(bool value) async {
    _keepScreenOn = value;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('rukn_keep_screen_on', _keepScreenOn);
  }

  Future<void> setToolbarShowIconsOnly(bool value) async {
    _toolbarShowIconsOnly = value;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('rukn_toolbar_icons_only', _toolbarShowIconsOnly);
  }

  Future<void> setSimpleUi(bool value) async {
    _isSimpleUi = value;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('rukn_simple_ui_mode', _isSimpleUi);
  }


  Future<void> saveToolbarCustomization({
    required List<String> orderedIds,
    required Set<String> hiddenIds,
  }) async {
    _toolbarOrder = List<String>.from(orderedIds);
    _hiddenTools = Set<String>.from(hiddenIds);
    if (_hiddenTools.length >= GulfThemes.allEditorTools.length) {
      _hiddenTools.remove(_toolbarOrder.first);
    }
    notifyListeners();

    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('rukn_toolbar_order', _toolbarOrder);
    await prefs.setStringList('rukn_hidden_tools', _hiddenTools.toList());
  }

  Future<void> resetToolbarToDefault() async {
    _toolbarOrder = GulfThemes.allEditorTools.map((e) => e.id).toList();
    _hiddenTools = GulfThemes.defaultHiddenToolIds;
    notifyListeners();

    final prefs = await SharedPreferences.getInstance();
    await prefs.remove('rukn_toolbar_order');
    await prefs.remove('rukn_hidden_tools');
  }

  Future<void> addCustomCategory(String name) async {
    final clean = name.trim();
    if (clean.isEmpty ||
        clean == 'الكل' ||
        clean == 'المثبتة' ||
        _customCategories.contains(clean)) {
      return;
    }
    _customCategories.add(clean);
    notifyListeners();
    await _persistCategories();
  }

  Future<void> renameCustomCategory(String oldName, String newName) async {
    final cleanNew = newName.trim();
    if (cleanNew.isEmpty || cleanNew == 'الكل' || cleanNew == 'المثبتة') return;
    final idx = _customCategories.indexOf(oldName);
    if (idx != -1 && !_customCategories.contains(cleanNew)) {
      _customCategories[idx] = cleanNew;
      notifyListeners();
      await _persistCategories();
    }
  }

  Future<void> reorderCustomCategory(int oldIndex, int newIndex) async {
    if (oldIndex < 0 || oldIndex >= _customCategories.length) return;
    if (newIndex > oldIndex) newIndex -= 1;
    newIndex = newIndex.clamp(0, _customCategories.length - 1);
    if (newIndex == oldIndex) return;
    final item = _customCategories.removeAt(oldIndex);
    _customCategories.insert(newIndex, item);
    notifyListeners();
    await _persistCategories();
  }

  Future<void> deleteCustomCategory(String name) async {
    _customCategories.remove(name);
    notifyListeners();
    await _persistCategories();
  }

  Future<void> resetCategoriesToDefault() async {
    _customCategories = List<String>.from(GulfThemes.defaultUserCategories);
    notifyListeners();
    await _persistCategories();
  }

  Future<void> _persistCategories() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(
      'rukn_custom_categories_v2',
      jsonEncode(_customCategories),
    );
  }
}
