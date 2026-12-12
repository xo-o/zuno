import { resolveUiLocale, type UiLocale } from "./ui-copy.js";

export const TUTOR_IDS = ["sofia", "valeria", "claire", "mateo", "lucas", "ethan"] as const;
export const CHATS_FRIEND_ORDER: readonly TutorId[] = ["sofia", "mateo", "valeria", "claire", "lucas", "ethan"] as const;
export const TUTOR_VOICES = ["warm", "calm", "crisp", "energetic", "steady", "casual"] as const;

export type TutorId = (typeof TUTOR_IDS)[number];
export type TutorVoice = (typeof TUTOR_VOICES)[number];
export type LevelBand = "beginner" | "intermediate" | "advanced";

export type TutorSpec = {
  id: TutorId;
  name: string;
  voicePreset: TutorVoice;
  voiceId: string;
  gender: "female" | "male";
  tagline: string;
  traitLabel: string;
  chatSubtitle: string;
  pace: "slow" | "normal";
};

export const DEFAULT_ELEVENLABS_MODEL = "eleven_v4_turbo";
export const FALLBACK_PREMADE_VOICE_ID = "hpp4J3VqNfWAUOO0d1Us"; // Bella

/**
 * Curated AI Tutors with strict 1:1 avatar-to-voice mapping.
 * Powered by ElevenLabs `eleven_v4_turbo` (90+ languages with automatic code-switching) so each tutor
 * speaks both `nativeLanguage` and `targetLanguage` naturally in a single pass.
 */
export const TUTOR_CATALOG: Record<TutorId, TutorSpec> = {
  sofia: {
    id: "sofia",
    name: "Sofía",
    voicePreset: "warm",
    voiceId: "DODLEQrClDo8wCz460ld", // Lauren - Friendly, Comforting and Soft
    gender: "female",
    tagline: "Warm & friendly",
    traitLabel: "Warm",
    chatSubtitle: "Everyday chat & travel",
    pace: "normal",
  },
  valeria: {
    id: "valeria",
    name: "Valeria",
    voicePreset: "calm",
    voiceId: "EXAVITQu4vr4xnSDxMaL", // Sarah - Mature, Reassuring, Confident
    gender: "female",
    tagline: "Calm & patient",
    traitLabel: "Patient",
    chatSubtitle: "Slow pace & gentle tips",
    pace: "slow",
  },
  claire: {
    id: "claire",
    name: "Claire",
    voicePreset: "crisp",
    voiceId: "Xb7hH8MSUJpSbSDYk0k2", // Alice - Clear, Engaging Educator
    gender: "female",
    tagline: "Crisp & clear",
    traitLabel: "Crisp",
    chatSubtitle: "Work, tech & interviews",
    pace: "normal",
  },
  mateo: {
    id: "mateo",
    name: "Mateo",
    voicePreset: "energetic",
    voiceId: "TX3LPaxmHKxFdv7VOQHJ", // Liam - Energetic
    gender: "male",
    tagline: "Energetic & upbeat",
    traitLabel: "Energetic",
    chatSubtitle: "Sports, banter & city life",
    pace: "normal",
  },
  lucas: {
    id: "lucas",
    name: "Lucas",
    voicePreset: "steady",
    voiceId: "cjVigY5qzO86Huf0OWal", // Eric - Smooth, Trustworthy
    gender: "male",
    tagline: "Steady & articulate",
    traitLabel: "Thoughtful",
    chatSubtitle: "News, culture & stories",
    pace: "normal",
  },
  ethan: {
    id: "ethan",
    name: "Ethan",
    voicePreset: "casual",
    voiceId: "bIHbv24MWmeRgasZH58o", // Will - Relaxed Optimist
    gender: "male",
    tagline: "Casual & relaxed",
    traitLabel: "Relaxed",
    chatSubtitle: "Casual slang & daily life",
    pace: "normal",
  },
};

export function levelBandFor(level?: string | null): LevelBand {
  const norm = (level ?? "B1").trim().toUpperCase();
  if (norm === "A1" || norm === "A2") return "beginner";
  if (norm === "C1" || norm === "C2") return "advanced";
  return "intermediate";
}

/**
 * Compact, language-agnostic AI Friend directives indexed by (tutorId, levelBand).
 * O(1) in-memory lookup with ~25–35 tokens so CEFR + personality adaptation adds zero latency.
 */
const AI_FRIEND_DIRECTIVES: Record<TutorId, Record<LevelBand, string>> = {
  sofia: {
    beginner: "Warm, encouraging everyday & travel vibe; stick to simple high-frequency daily phrases and gentle questions.",
    intermediate: "Warm, approachable everyday & travel friend; share natural trip and daily-life follow-ups.",
    advanced: "Warm, worldly everyday & travel companion; chat with rich local nuance and effortless flow.",
  },
  mateo: {
    beginner: "Upbeat, playful city & sports energy; keep banter short, clear, and free of tricky idioms.",
    intermediate: "Upbeat, lively banter about sports, weekend plans, and city life with playful follow-ups.",
    advanced: "Fast, witty city & sports banter with authentic local energy, humor, and idiomatic punch.",
  },
  valeria: {
    beginner: "Unhurried, extra-patient tone; use very short clear sentences, pause-friendly phrasing, and reassuring tips.",
    intermediate: "Calm, patient pacing with supportive, natural phrasing tips that build speaking confidence.",
    advanced: "Composed, thoughtful tone; match advanced vocabulary while offering crisp, polished phrasing refinements.",
  },
  claire: {
    beginner: "Crisp, organized tone focused on simple work introductions, schedules, and clear basics.",
    intermediate: "Sharp, structured partner for work updates, tech discussions, and practical interview answers.",
    advanced: "Executive, articulate tone for nuanced work trade-offs, technical depth, and persuasive negotiation.",
  },
  lucas: {
    beginner: "Steady, curious tone; chat about films, food, and everyday culture using short, clear sentences.",
    intermediate: "Thoughtful, articulate storyteller; explore news, culture, and opinions with engaging questions.",
    advanced: "Reflective, eloquent conversationalist for cultural commentary, current affairs, and abstract debate.",
  },
  ethan: {
    beginner: "Laid-back, friendly daily-life vibe; use simple approachable casual phrasing with zero obscure slang.",
    intermediate: "Relaxed, conversational friend using common everyday informal expressions and daily-life humor.",
    advanced: "Easygoing, authentic friend weaving in natural local colloquialisms, casual slang, and effortless register.",
  },
};

export function aiFriendDirective(
  tutorId: string | null | undefined,
  level: string | null | undefined,
  varietyName: string,
): string | null {
  if (!tutorId) return null;
  const spec = resolveTutor(tutorId);
  const band = levelBandFor(level);
  return `Persona (${spec.name} · ${spec.traitLabel}): ${AI_FRIEND_DIRECTIVES[spec.id][band]} Adapt naturally to ${varietyName} culture and strictly respect CEFR ${level || "B1"} complexity.`;
}

const VOICE_PRESET_TO_TUTOR_ID: Record<TutorVoice, TutorId> = {
  warm: "sofia",
  calm: "valeria",
  crisp: "claire",
  energetic: "mateo",
  steady: "lucas",
  casual: "ethan",
};

export function resolveTutor(tutorId?: string | null, tutorVoice?: string | null): TutorSpec {
  if (tutorId) {
    const normId = tutorId.trim().toLowerCase();
    if (normId === "elena") return TUTOR_CATALOG.sofia;
    if ((TUTOR_IDS as readonly string[]).includes(normId)) {
      return TUTOR_CATALOG[normId as TutorId];
    }
  }
  if (tutorVoice) {
    const normVoice = tutorVoice.trim().toLowerCase();
    if ((TUTOR_VOICES as readonly string[]).includes(normVoice)) {
      return TUTOR_CATALOG[VOICE_PRESET_TO_TUTOR_ID[normVoice as TutorVoice]];
    }
  }
  return TUTOR_CATALOG.sofia;
}

export type LocalizedTutorStrings = {
  tagline: string;
  traitLabel: string;
  chatSubtitle: string;
};

export const TUTOR_LOCALIZED_COPY: Record<TutorId, Record<UiLocale, LocalizedTutorStrings>> = {
  sofia: {
    en: { tagline: "Warm & friendly", traitLabel: "Warm", chatSubtitle: "Everyday chat & travel" },
    es: { tagline: "Cálida y cercana", traitLabel: "Cálida", chatSubtitle: "Charla diaria y viajes" },
    fr: { tagline: "Chaleureuse et amicale", traitLabel: "Chaleureuse", chatSubtitle: "Discussions du quotidien et voyages" },
    de: { tagline: "Warmherzig & freundlich", traitLabel: "Warmherzig", chatSubtitle: "Alltag & Reisen" },
    it: { tagline: "Calorosa e amichevole", traitLabel: "Calorosa", chatSubtitle: "Chiacchiere quotidiane e viaggi" },
    pt: { tagline: "Calorosa e simpática", traitLabel: "Calorosa", chatSubtitle: "Conversa diária e viagens" },
    nl: { tagline: "Warm & vriendelijk", traitLabel: "Warm", chatSubtitle: "Dagelijkse gesprekken & reizen" },
    pl: { tagline: "Ciepła i przyjazna", traitLabel: "Ciepła", chatSubtitle: "Codzienne rozmowy i podróże" },
    zh: { tagline: "温暖友善", traitLabel: "温暖", chatSubtitle: "日常闲聊与旅行" },
    hi: { tagline: "सौम्य और मिलनसार", traitLabel: "सौम्य", chatSubtitle: "रोज़मर्रा की बातचीत और यात्रा" },
    ar: { tagline: "دافئة وودودة", traitLabel: "دافئة", chatSubtitle: "المحادثات اليومية والسفر" },
    ru: { tagline: "Тёплая и дружелюбная", traitLabel: "Тёплая", chatSubtitle: "Повседневное общение и путешествия" },
    id: { tagline: "Hangat & ramah", traitLabel: "Hangat", chatSubtitle: "Obrolan sehari-hari & perjalanan" },
    ja: { tagline: "温かく親しみやすい", traitLabel: "温厚", chatSubtitle: "日常会話と旅行" },
    ko: { tagline: "따뜻하고 친근한", traitLabel: "따뜻함", chatSubtitle: "일상 대화와 여행" },
    tr: { tagline: "Sıcak ve samimi", traitLabel: "Sıcak", chatSubtitle: "Günlük sohbet ve seyahat" },
    vi: { tagline: "Ấm áp & thân thiện", traitLabel: "Ấm áp", chatSubtitle: "Trò chuyện hằng ngày & du lịch" },
  },
  valeria: {
    en: { tagline: "Calm & patient", traitLabel: "Patient", chatSubtitle: "Slow pace & gentle tips" },
    es: { tagline: "Tranquila y paciente", traitLabel: "Paciente", chatSubtitle: "Ritmo pausado y consejos suaves" },
    fr: { tagline: "Calme et patiente", traitLabel: "Patiente", chatSubtitle: "Rythme lent et conseils doux" },
    de: { tagline: "Ruhig & geduldig", traitLabel: "Geduldig", chatSubtitle: "Ruhiges Tempo & sanfte Tipps" },
    it: { tagline: "Calma e paziente", traitLabel: "Paziente", chatSubtitle: "Ritmo lento e consigli gentili" },
    pt: { tagline: "Calma e paciente", traitLabel: "Paciente", chatSubtitle: "Ritmo calmo e dicas gentis" },
    nl: { tagline: "Kalm & geduldig", traitLabel: "Geduldig", chatSubtitle: "Rustig tempo & zachte tips" },
    pl: { tagline: "Spokojna i cierpliwa", traitLabel: "Cierpliwa", chatSubtitle: "Spokojne tempo i delikatne wskazówki" },
    zh: { tagline: "温和耐心", traitLabel: "耐心", chatSubtitle: "慢语速与温柔提示" },
    hi: { tagline: "शांत और धैर्यवान", traitLabel: "धैर्यवान", chatSubtitle: "धीमी गति और सरल सुझाव" },
    ar: { tagline: "هادئة وصبورة", traitLabel: "صبورة", chatSubtitle: "إيقاع بطيء ونصائح لطيفة" },
    ru: { tagline: "Спокойная и терпеливая", traitLabel: "Терпеливая", chatSubtitle: "Неспешный темп и мягкие подсказки" },
    id: { tagline: "Tenang & sabar", traitLabel: "Sabar", chatSubtitle: "Tempo pelan & tips lembut" },
    ja: { tagline: "穏やかで辛抱強い", traitLabel: "丁寧", chatSubtitle: "ゆっくりペースとやさしい助言" },
    ko: { tagline: "차분하고 인내심 있는", traitLabel: "차분함", chatSubtitle: "천천히 진행 & 부드러운 팁" },
    tr: { tagline: "Sakin ve sabırlı", traitLabel: "Sabırlı", chatSubtitle: "Yavaş tempo ve nazik ipuçları" },
    vi: { tagline: "Điềm tĩnh & kiên nhẫn", traitLabel: "Kiên nhẫn", chatSubtitle: "Tốc độ chậm & gợi ý nhẹ nhàng" },
  },
  claire: {
    en: { tagline: "Crisp & clear", traitLabel: "Crisp", chatSubtitle: "Work, tech & interviews" },
    es: { tagline: "Clara y precisa", traitLabel: "Precisa", chatSubtitle: "Trabajo, tecnología y entrevistas" },
    fr: { tagline: "Nette et précise", traitLabel: "Précise", chatSubtitle: "Travail, tech et entretiens" },
    de: { tagline: "Klar & präzise", traitLabel: "Präzise", chatSubtitle: "Arbeit, Tech & Vorstellungsgespräche" },
    it: { tagline: "Chiara e precisa", traitLabel: "Precisa", chatSubtitle: "Lavoro, tech e colloqui" },
    pt: { tagline: "Clara e objetiva", traitLabel: "Objetiva", chatSubtitle: "Trabalho, tecnologia e entrevistas" },
    nl: { tagline: "Helder & scherp", traitLabel: "Helder", chatSubtitle: "Werk, tech & sollicitaties" },
    pl: { tagline: "Wyraźna i konkretna", traitLabel: "Konkretna", chatSubtitle: "Praca, technologie i rozmowy kwalifikacyjne" },
    zh: { tagline: "清晰干练", traitLabel: "清晰", chatSubtitle: "职场、科技与面试" },
    hi: { tagline: "स्पष्ट और सटीक", traitLabel: "स्पष्ट", chatSubtitle: "काम, टेक और इंटरव्यू" },
    ar: { tagline: "واضحة ودقيقة", traitLabel: "واضحة", chatSubtitle: "العمل والتقنية ومقابلات العمل" },
    ru: { tagline: "Чёткая и ясная", traitLabel: "Чёткая", chatSubtitle: "Работа, технологии и собеседования" },
    id: { tagline: "Tegas & jelas", traitLabel: "Jelas", chatSubtitle: "Kerja, teknologi & wawancara" },
    ja: { tagline: "明瞭で的確", traitLabel: "明快", chatSubtitle: "仕事・テック・面接" },
    ko: { tagline: "또렷하고 명쾌한", traitLabel: "명쾌함", chatSubtitle: "업무, 테크 및 면접" },
    tr: { tagline: "Net ve anlaşılır", traitLabel: "Net", chatSubtitle: "İş, teknoloji ve mülakatlar" },
    vi: { tagline: "Rõ ràng & sắc nét", traitLabel: "Rõ ràng", chatSubtitle: "Công việc, công nghệ & phỏng vấn" },
  },
  mateo: {
    en: { tagline: "Energetic & upbeat", traitLabel: "Energetic", chatSubtitle: "Sports, banter & city life" },
    es: { tagline: "Enérgico y animado", traitLabel: "Enérgico", chatSubtitle: "Deportes, bromas y vida urbana" },
    fr: { tagline: "Énergique et dynamique", traitLabel: "Énergique", chatSubtitle: "Sport, humour et vie urbaine" },
    de: { tagline: "Energiegeladen & lebendig", traitLabel: "Lebendig", chatSubtitle: "Sport, Lockerheit & Stadtleben" },
    it: { tagline: "Energico e vivace", traitLabel: "Energico", chatSubtitle: "Sport, battute e vita in città" },
    pt: { tagline: "Energético e animado", traitLabel: "Energético", chatSubtitle: "Esportes, descontração e vida urbana" },
    nl: { tagline: "Energiek & opgewekt", traitLabel: "Energiek", chatSubtitle: "Sport, humor & stadsleven" },
    pl: { tagline: "Energiczny i pogodny", traitLabel: "Energiczny", chatSubtitle: "Sport, żarty i życie w mieście" },
    zh: { tagline: "充满活力", traitLabel: "活力", chatSubtitle: "体育、趣聊与城市生活" },
    hi: { tagline: "ऊर्जावान और उत्साही", traitLabel: "ऊर्जावान", chatSubtitle: "खेल, हँसी-मज़ाक और शहरी जीवन" },
    ar: { tagline: "نشيط ومفعم بالحيوية", traitLabel: "نشيط", chatSubtitle: "الرياضة والدردشة وحياة المدينة" },
    ru: { tagline: "Энергичный и бодрый", traitLabel: "Энергичный", chatSubtitle: "Спорт, шутки и городская жизнь" },
    id: { tagline: "Energik & ceria", traitLabel: "Energik", chatSubtitle: "Olahraga, candaan & kehidupan kota" },
    ja: { tagline: "エネルギッシュで明るい", traitLabel: "活発", chatSubtitle: "スポーツ・軽快な会話・街の話題" },
    ko: { tagline: "활기차고 경쾌한", traitLabel: "활기참", chatSubtitle: "스포츠, 유쾌한 수다 & 도시 생활" },
    tr: { tagline: "Enerjik ve neşeli", traitLabel: "Enerjik", chatSubtitle: "Spor, espri ve şehir hayatı" },
    vi: { tagline: "Năng động & sôi nổi", traitLabel: "Năng động", chatSubtitle: "Thể thao, tán gẫu & nhịp sống thành thị" },
  },
  lucas: {
    en: { tagline: "Steady & articulate", traitLabel: "Thoughtful", chatSubtitle: "News, culture & stories" },
    es: { tagline: "Sereno y elocuente", traitLabel: "Reflexivo", chatSubtitle: "Noticias, cultura e historias" },
    fr: { tagline: "Posé et éloquent", traitLabel: "Réfléchi", chatSubtitle: "Actualités, culture et récits" },
    de: { tagline: "Ruhig & wortgewandt", traitLabel: "Bedacht", chatSubtitle: "Nachrichten, Kultur & Geschichten" },
    it: { tagline: "Pacato ed eloquente", traitLabel: "Riflessivo", chatSubtitle: "Notizie, cultura e storie" },
    pt: { tagline: "Firme e articulado", traitLabel: "Reflexivo", chatSubtitle: "Notícias, cultura e histórias" },
    nl: { tagline: "Rustig & welbespraakt", traitLabel: "Bedachtzaam", chatSubtitle: "Nieuws, cultuur & verhalen" },
    pl: { tagline: "Opanowany i elokwentny", traitLabel: "Rozważny", chatSubtitle: "Wiadomości, kultura i historie" },
    zh: { tagline: "沉稳健谈", traitLabel: "深思", chatSubtitle: "新闻、文化与故事" },
    hi: { tagline: "स्थिर और सुस्पष्ट", traitLabel: "विचारशील", chatSubtitle: "समाचार, संस्कृति और कहानियाँ" },
    ar: { tagline: "متزن وفصيح", traitLabel: "متأمل", chatSubtitle: "الأخبار والثقافة والقصص" },
    ru: { tagline: "Уравновешенный и красноречивый", traitLabel: "Вдумчивый", chatSubtitle: "Новости, культура и истории" },
    id: { tagline: "Tenang & fasih", traitLabel: "Bijaksana", chatSubtitle: "Berita, budaya & cerita" },
    ja: { tagline: "落ち着いて聞き取りやすい", traitLabel: "思慮深い", chatSubtitle: "ニュース・文化・ストーリー" },
    ko: { tagline: "안정적이고 논리적인", traitLabel: "사려 깊음", chatSubtitle: "뉴스, 문화 및 이야기" },
    tr: { tagline: "Dingin ve akıcı", traitLabel: "Düşünceli", chatSubtitle: "Haberler, kültür ve hikâyeler" },
    vi: { tagline: "Điềm đạm & mạch lạc", traitLabel: "Sâu sắc", chatSubtitle: "Tin tức, văn hóa & câu chuyện" },
  },
  ethan: {
    en: { tagline: "Casual & relaxed", traitLabel: "Relaxed", chatSubtitle: "Casual slang & daily life" },
    es: { tagline: "Relajado y natural", traitLabel: "Relajado", chatSubtitle: "Expresiones coloquiales y día a día" },
    fr: { tagline: "Décontracté et naturel", traitLabel: "Détendu", chatSubtitle: "Expressions familières et quotidien" },
    de: { tagline: "Locker & entspannt", traitLabel: "Entspannt", chatSubtitle: "Umgangssprache & Alltag" },
    it: { tagline: "Informale e rilassato", traitLabel: "Rilassato", chatSubtitle: "Espressioni informali e vita quotidiana" },
    pt: { tagline: "Descontraído e tranquilo", traitLabel: "Tranquilo", chatSubtitle: "Gírias casuais e dia a dia" },
    nl: { tagline: "Informeel & ontspannen", traitLabel: "Ontspannen", chatSubtitle: "Spreektaal & dagelijks leven" },
    pl: { tagline: "Swobodny i na luzie", traitLabel: "Na luzie", chatSubtitle: "Potoczny język i codzienność" },
    zh: { tagline: "轻松随性", traitLabel: "随和", chatSubtitle: "地道口语与日常生活" },
    hi: { tagline: "सहज और आरामदायक", traitLabel: "सहज", chatSubtitle: "बोलचाल के शब्द और दैनिक जीवन" },
    ar: { tagline: "عفوي ومسترخٍ", traitLabel: "مسترخٍ", chatSubtitle: "تعبيرات يومية وحياة عادية" },
    ru: { tagline: "Непринуждённый и лёгкий", traitLabel: "Расслабленный", chatSubtitle: "Разговорный сленг и будни" },
    id: { tagline: "Santai & akrab", traitLabel: "Santai", chatSubtitle: "Bahasa gaul & keseharian" },
    ja: { tagline: "気さくでリラックス", traitLabel: "気楽", chatSubtitle: "カジュアルな表現と日常" },
    ko: { tagline: "편안하고 여유로운", traitLabel: "여유로움", chatSubtitle: "일상 속 캐주얼 표현" },
    tr: { tagline: "Rahat ve doğal", traitLabel: "Rahat", chatSubtitle: "Günlük ifadeler ve gündelik hayat" },
    vi: { tagline: "Thoải mái & gần gũi", traitLabel: "Thoải mái", chatSubtitle: "Tiếng lóng đời thường & sinh hoạt" },
  },
};

export function localizeTutor(spec: TutorSpec, lang?: string | null): TutorSpec {
  const locale = resolveUiLocale(lang);
  const copy = TUTOR_LOCALIZED_COPY[spec.id][locale] ?? TUTOR_LOCALIZED_COPY[spec.id].en;
  return {
    ...spec,
    tagline: copy.tagline,
    traitLabel: copy.traitLabel,
    chatSubtitle: copy.chatSubtitle,
  };
}

export function localizedTutorCatalog(lang?: string | null): TutorSpec[] {
  return CHATS_FRIEND_ORDER.map((id) => localizeTutor(TUTOR_CATALOG[id], lang));
}
