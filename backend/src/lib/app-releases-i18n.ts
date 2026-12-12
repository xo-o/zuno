import type { UiLocale } from "./ui-copy.js";

export interface LocalizedReleaseCopy {
  summary: string;
  highlights: Array<{
    title: string;
    description: string;
  }>;
}

type NonEnLocale = Exclude<UiLocale, "en">;

/**
 * Localized release notes for each Android release version across all 16 non-English UI locales
 * (English lives directly in `ANDROID_RELEASES`).
 */
export const RELEASE_TRANSLATIONS: Record<string, Record<NonEnLocale, LocalizedReleaseCopy>> = {
  "1.0.20": {
    es: {
      summary:
        "Transiciones más fluidas del orbe de ZunoAI en Inicio, escritura multilínea en chats, reanudación de Free Talk con contexto completo e Ideas más inteligentes.",
      highlights: [
        {
          title: "Orbe de inicio y llamadas más fluidos",
          description:
            "Al tocar el orbe en Inicio cambia al instante al estado Conectando y pasa sin cortes a tu llamada de voz con Zuno al mantenerlo pulsado.",
        },
        {
          title: "Teclado multilínea en chats",
          description:
            "Pulsa Enter en tu teclado para añadir saltos de línea en cualquier chat y envía el mensaje solo al tocar el botón Enviar.",
        },
        {
          title: "Free Talk con memoria completa",
          description:
            "Al continuar una sesión reciente de Free Talk desde el menú lateral se abre tu chat y el orbe de voz de Zuno recordando toda la conversación.",
        },
        {
          title: "Ideas adaptadas al historial",
          description:
            "Ideas ahora usa tu conversación reciente y ofrece saludos naturales para romper el hielo al iniciar un chat nuevo.",
        },
      ],
    },
    fr: {
      summary:
        "Transitions plus fluides de l’orbe d’accueil, saisie multiligne dans les chats, reprise de Free Talk avec tout le contexte et Idées plus pertinentes.",
      highlights: [
        {
          title: "Orbe d’accueil et transitions d’appel fluides",
          description:
            "Toucher l’orbe sur l’accueil passe immédiatement en état Connexion puis enchaîne en douceur vers votre appel vocal Zuno en maintenant appuyé.",
        },
        {
          title: "Clavier multiligne dans les chats",
          description:
            "Appuyez sur Entrée pour insérer un saut de ligne dans chaque chat et envoyez votre message uniquement avec le bouton Envoyer.",
        },
        {
          title: "Reprise de Free Talk avec contexte complet",
          description:
            "Reprendre une session Free Talk récente depuis le menu ouvre votre chat et l’orbe vocal Zuno en conservant toute la conversation.",
        },
        {
          title: "Idées adaptées à l’historique",
          description:
            "Idées s’appuie désormais sur vos derniers messages et propose des salutations naturelles pour démarrer une nouvelle discussion.",
        },
      ],
    },
    de: {
      summary:
        "Flüssigere Start-Orb-Übergänge, mehrzeiliges Tippen im Chat, nahtloses Fortsetzen von Free Talk mit vollem Kontext und klügere Ideen-Tipps.",
      highlights: [
        {
          title: "Nahtlose Start-Orb- & Sprachübergänge",
          description:
            "Beim Berühren des Start-Orbs wechselt er sofort in den Verbindungszustand und geht beim Halten flüssig in deinen Zuno-Sprachanruf über.",
        },
        {
          title: "Mehrzeilige Chat-Tastatur",
          description:
            "Drücke Enter für Zeilenumbrüche in jedem Chat und sende Nachrichten erst, wenn du auf den Senden-Button tippst.",
        },
        {
          title: "Free Talk mit vollem Verlauf fortsetzen",
          description:
            "Beim Fortsetzen einer letzten Free-Talk-Sitzung aus der Seitenleiste öffnen sich dein Chat und der Zuno-Sprach-Orb mit voller Erinnerung.",
        },
        {
          title: "Verlaufsbewusste Ideen-Tipps",
          description:
            "Ideen passen sich jetzt an deine letzten Nachrichten an und zeigen natürliche Begrüßungen zum Start eines neuen Chats.",
        },
      ],
    },
    it: {
      summary:
        "Transizioni più fluide dell’orbe Home, scrittura su più righe in chat, ripresa di Free Talk con tutto il contesto e Idee più intelligenti.",
      highlights: [
        {
          title: "Transizioni fluide tra Home e chiamata",
          description:
            "Toccando l’orbe nella Home passa subito allo stato Connessione e si trasforma senza stacchi nella chiamata vocale con Zuno tenendo premuto.",
        },
        {
          title: "Tastiera multilinea nelle chat",
          description:
            "Premi Invio sulla tastiera per andare a capo in ogni chat e invia il messaggio solo quando tocchi il pulsante Invia.",
        },
        {
          title: "Ripresa Free Talk con contesto completo",
          description:
            "Continuare una sessione Free Talk dalla barra laterale apre la tua chat e l’orbe vocale di Zuno ricordando la conversazione precedente.",
        },
        {
          title: "Idee basate sulla cronologia",
          description:
            "Idee ora si adatta ai tuoi messaggi recenti e propone saluti naturali per iniziare una nuova chat.",
        },
      ],
    },
    pt: {
      summary:
        "Transições mais suaves do orbe na tela inicial, digitação em várias linhas nos chats, retomada do Free Talk com contexto completo e Ideias mais inteligentes.",
      highlights: [
        {
          title: "Transições suaves do orbe inicial",
          description:
            "Tocar no orbe da tela inicial muda imediatamente para Conectando e transita suavemente para sua chamada de voz com o Zuno ao segurar.",
        },
        {
          title: "Teclado multilinha nos chats",
          description:
            "Pressione Enter no teclado para quebrar linhas em qualquer chat e envie a mensagem apenas ao tocar no botão Enviar.",
        },
        {
          title: "Retomada do Free Talk com contexto",
          description:
            "Continuar uma sessão recente de Free Talk pela barra lateral abre seu chat e o orbe de voz do Zuno lembrando toda a conversa.",
        },
        {
          title: "Ideias baseadas no histórico",
          description:
            "Ideias agora considera suas mensagens recentes e sugere cumprimentos naturais ao começar um novo chat.",
        },
      ],
    },
    nl: {
      summary:
        "Vloeiendere start-orb-overgangen, meerdere regels typen in chats, Free Talk hervatten met volledige context en slimmere Ideeën-tips.",
      highlights: [
        {
          title: "Vloeiende overgangen van start-orb naar gesprek",
          description:
            "Zodra je de orb op het startscherm aanraakt schakelt hij direct naar Verbinden en gaat bij vasthouden naadloos over in je Zuno-spraakgesprek.",
        },
        {
          title: "Meerdere regels typen in chats",
          description:
            "Druk op Enter voor een nieuwe regel in elke chat en verstuur berichten pas wanneer je op de verzendknop tikt.",
        },
        {
          title: "Free Talk hervatten met volledige context",
          description:
            "Een recente Free Talk-sessie hervatten vanuit het zijmenu opent je chat en Zuno-spraakorb met het volledige gespreksgeheugen.",
        },
        {
          title: "Ideeën op basis van je gespreksverloop",
          description:
            "Ideeën stemt tips nu af op je recente berichten en biedt natuurlijke begroetingen bij een nieuwe chat.",
        },
      ],
    },
    pl: {
      summary:
        "Płynniejsze przejścia sfery na ekranie głównym, pisanie wieloliniowe w czatach, wznawianie Free Talk z pełnym kontekstem i mądrzejsze Pomysły.",
      highlights: [
        {
          title: "Płynne przejścia sfery do połączenia",
          description:
            "Dotknięcie sfery na ekranie głównym od razu uruchamia animację Łączenie i płynnie przechodzi do rozmowy głosowej z Zuno po przytrzymaniu.",
        },
        {
          title: "Klawiatura wieloliniowa w czatach",
          description:
            "Naciśnij Enter, aby dodać nową linię w każdym czacie, a wiadomość wyślij dopiero przyciskiem Wyślij.",
        },
        {
          title: "Wznawianie Free Talk z pełną pamięcią",
          description:
            "Kontynuowanie ostatniej sesji Free Talk z panelu bocznego otwiera czat i sferę głosową Zuno z pełnym kontekstem rozmowy.",
        },
        {
          title: "Pomysły dopasowane do historii",
          description:
            "Pomysły analizują ostatnie wiadomości i podpowiadają naturalne powitania na start nowej rozmowy.",
        },
      ],
    },
    zh: {
      summary:
        "主屏光球通话过渡更顺滑、聊天支持多行换行输入、Free Talk 续聊保留完整上下文，以及更懂历史对话的灵感提示。",
      highlights: [
        {
          title: "主屏光球无缝过渡通话",
          description:
            "按下主屏光球即刻切换为连接中动画，长按后平滑过渡到 Zuno 语音通话。",
        },
        {
          title: "聊天键盘支持多行输入",
          description:
            "在任意聊天中按回车键即可换行，仅在点击发送按钮时发出消息。",
        },
        {
          title: "Free Talk 续聊保留完整记忆",
          description:
            "从侧边栏继续最近的 Free Talk 会话会直接打开聊天和 Zuno 语音光球，并记住之前的对话内容。",
        },
        {
          title: "基于上下文的灵感提示",
          description:
            "灵感提示现会根据最近对话生成建议，新对话时也会提供自然开场白和问候语。",
        },
      ],
    },
    hi: {
      summary:
        "होम ऑर्ब से कॉल का सहज ट्रांज़िशन, चैट में मल्टी-लाइन टाइपिंग, पूरे संदर्भ के साथ Free Talk जारी रखना और स्मार्ट आइडिया सुझाव।",
      highlights: [
        {
          title: "होम ऑर्ब और वॉइस कॉल का सहज ट्रांज़िशन",
          description:
            "होम ऑर्ब को छूते ही वह तुरंत कनेक्टिंग अवस्था में बदल जाता है और दबाए रखने पर सहजता से Zuno वॉइस कॉल शुरू करता है।",
        },
        {
          title: "चैट में मल्टी-लाइन कीबोर्ड",
          description:
            "हर चैट में नई लाइन जोड़ने के लिए Enter दबाएँ और संदेश केवल भेजें बटन टैप करने पर भेजें।",
        },
        {
          title: "पूरे संदर्भ के साथ Free Talk जारी रखें",
          description:
            "साइडबार से पिछला Free Talk सत्र जारी रखने पर आपकी चैट और Zuno वॉइस ऑर्ब पिछली बातचीत की पूरी याद के साथ खुलते हैं।",
        },
        {
          title: "बातचीत के अनुसार स्मार्ट आइडिया",
          description:
            "आइडिया अब आपकी हालिया बातचीत के अनुसार सुझाव देता है और नई चैट शुरू करने पर सहज अभिवादन दिखाता है।",
        },
      ],
    },
    ar: {
      summary:
        "انتقالات أكثر سلاسة لكرة الصفحة الرئيسية، والكتابة متعددة الأسطر في المحادثات، واستئناف Free Talk بالسياق الكامل، واقتراحات أفكار أذكى.",
      highlights: [
        {
          title: "انتقال سلس من كرة الرئيسية إلى المكالمة",
          description:
            "عند لمس الكرة في الرئيسية تتحول فورًا إلى حالة الاتصال وتنتقل بسلاسة إلى مكالمة Zuno الصوتية عند الضغط المطوّل.",
        },
        {
          title: "كتابة متعددة الأسطر في المحادثات",
          description:
            "اضغط Enter في لوحة المفاتيح لإضافة سطر جديد في أي محادثة، وأرسل الرسالة فقط عند النقر على زر الإرسال.",
        },
        {
          title: "استئناف Free Talk بكامل السياق",
          description:
            "متابعة جلسة Free Talk حديثة من القائمة الجانبية تفتح محادثتك وكرة Zuno الصوتية مع تذكّر المحادثة السابقة.",
        },
        {
          title: "أفكار متوافقة مع سجل المحادثة",
          description:
            "تعتمد الأفكار الآن على رسائلك الأخيرة وتقترح تحيات طبيعية لبدء المحادثات الجديدة.",
        },
      ],
    },
    ru: {
      summary:
        "Более плавные переходы сферы на главном экране, многострочный ввод в чатах, продолжение Free Talk с полным контекстом и умные подсказки Идей.",
      highlights: [
        {
          title: "Плавный переход сферы в голосовой звонок",
          description:
            "При касании сфера на главном экране сразу переходит в состояние подключения и плавно перетекает в звонок Zuno при удержании.",
        },
        {
          title: "Многострочный ввод в чатах",
          description:
            "Нажимайте Enter на клавиатуре для переноса строки в любом чате, а отправляйте сообщение только кнопкой «Отправить».",
        },
        {
          title: "Продолжение Free Talk с полной памятью",
          description:
            "Открытие недавней сессии Free Talk из бокового меню возвращает вас в чат и голосовую сферу Zuno с сохранением контекста.",
        },
        {
          title: "Подсказки Идей с учётом истории",
          description:
            "Идеи теперь опираются на последние сообщения и предлагают естественные приветствия в начале нового чата.",
        },
      ],
    },
    id: {
      summary:
        "Transisi bola Beranda yang lebih mulus, pengetikan multi-baris di chat, lanjutkan Free Talk dengan konteks penuh, dan saran Ide yang lebih pintar.",
      highlights: [
        {
          title: "Transisi mulus bola Beranda ke panggilan",
          description:
            "Menyentuh bola di Beranda langsung berubah ke status Menghubungkan dan beralih mulus ke panggilan suara Zuno saat ditahan.",
        },
        {
          title: "Keyboard multi-baris di semua chat",
          description:
            "Tekan Enter di keyboard untuk membuat baris baru di setiap chat, dan kirim pesan hanya saat mengetuk tombol Kirim.",
        },
        {
          title: "Lanjutkan Free Talk dengan konteks penuh",
          description:
            "Melanjutkan sesi Free Talk terbaru dari sidebar kini membuka chat dan bola suara Zuno sambil mengingat percakapan sebelumnya.",
        },
        {
          title: "Ide sesuai riwayat percakapan",
          description:
            "Ide kini menyesuaikan saran dengan pesan terakhirmu dan menampilkan sapaan natural saat memulai chat baru.",
        },
      ],
    },
    ja: {
      summary:
        "ZunoAI のホームオーブ遷移をより滑らかに、チャットでの改行入力、文脈を保持した Free Talk 再開、会話履歴に応じたアイデア提案を追加しました。",
      highlights: [
        {
          title: "ホームオーブから通話へのシームレスな遷移",
          description:
            "ホームのオーブに触れると即座に接続中アニメーションになり、長押しするとそのまま Zuno 音声通話へ滑らかに移行します。",
        },
        {
          title: "チャットの複数行入力に対応",
          description:
            "すべてのチャットでキーボードの Enter から改行でき、送信ボタンをタップしたときだけ送信されます。",
        },
        {
          title: "文脈を保った Free Talk の再開",
          description:
            "サイドバーから最近の Free Talk を続けると、以前の会話内容を記憶したままチャットと Zuno 音声オーブが開きます。",
        },
        {
          title: "会話履歴に合わせたアイデア提案",
          description:
            "直近のやり取りを踏まえてヒントを提案し、新しいチャットでは自然な挨拶やきっかけを表示します。",
        },
      ],
    },
    ko: {
      summary:
        "더 부드러운 홈 오브 통화 전환, 채팅 줄바꿈 입력, 대화 맥락을 유지하는 Free Talk 이어하기, 히스토리 기반 아이디어 추천이 개선되었습니다.",
      highlights: [
        {
          title: "매끄러운 홈 오브 및 음성 통화 전환",
          description:
            "홈 오브를 누르는 즉시 연결 중 상태로 전환되며 길게 누르면 Zuno 음성 통화로 자연스럽게 이어집니다.",
        },
        {
          title: "채팅 여러 줄 입력 지원",
          description:
            "모든 채팅에서 키보드 Enter 키로 줄바꿈을 입력하고 전송 버튼을 눌렀을 때만 메시지가 전송됩니다.",
        },
        {
          title: "이전 맥락을 기억하는 Free Talk 이어하기",
          description:
            "사이드바에서 최근 Free Talk 세션을 이어가면 이전 대화를 기억한 상태로 채팅과 Zuno 음성 오브가 열립니다.",
        },
        {
          title: "대화 기록 기반 아이디어 팁",
          description:
            "최근 대화 흐름에 맞춰 아이디어를 추천하고 새 채팅에서는 자연스러운 인사와 첫 질문을 제안합니다.",
        },
      ],
    },
    tr: {
      summary:
        "Daha akıcı Ana Sayfa küre geçişleri, sohbetlerde çok satırlı yazma, tam bağlamla Free Talk devamı ve geçmişe duyarlı Fikir önerileri.",
      highlights: [
        {
          title: "Kusursuz Ana Sayfa küresi ve arama geçişi",
          description:
            "Ana Sayfadaki küreye dokunur dokunmaz Bağlanıyor durumuna geçer ve basılı tuttuğunuzda Zuno sesli aramasına akıcı biçimde bağlanır.",
        },
        {
          title: "Sohbetlerde çok satırlı klavye",
          description:
            "Her sohbette yeni satır eklemek için klavyede Enter’a basın ve mesajları yalnızca Gönder düğmesine dokunarak gönderin.",
        },
        {
          title: "Tam hafızayla Free Talk devamı",
          description:
            "Yan menüden son bir Free Talk oturumuna devam etmek, önceki konuşmanızı hatırlayarak sohbeti ve Zuno Ses Küresini açar.",
        },
        {
          title: "Sohbet geçmişine duyarlı Fikirler",
          description:
            "Fikirler artık son mesajlarınıza göre öneriler sunar ve yeni sohbet başlatırken doğal selamlamalar gösterir.",
        },
      ],
    },
    vi: {
      summary:
        "Chuyển đổi quả cầu Trang chủ mượt mà hơn, nhập nhiều dòng trong chat, tiếp tục Free Talk giữ trọn ngữ cảnh và gợi ý Ý tưởng thông minh hơn.",
      highlights: [
        {
          title: "Chuyển đổi mượt mà từ quả cầu Trang chủ sang cuộc gọi",
          description:
            "Chạm vào quả cầu trên Trang chủ sẽ chuyển ngay sang trạng thái Đang kết nối và chuyển tiếp mượt mà vào cuộc gọi thoại Zuno khi giữ.",
        },
        {
          title: "Bàn phím nhập nhiều dòng trong chat",
          description:
            "Nhấn Enter trên bàn phím để xuống dòng trong mọi cuộc trò chuyện và chỉ gửi tin nhắn khi bạn chạm nút Gửi.",
        },
        {
          title: "Tiếp tục Free Talk với đầy đủ ngữ cảnh",
          description:
            "Tiếp tục phiên Free Talk gần đây từ thanh bên sẽ mở cuộc trò chuyện và quả cầu thoại Zuno mà vẫn nhớ nội dung trước đó.",
        },
        {
          title: "Ý tưởng bám sát lịch sử trò chuyện",
          description:
            "Ý tưởng nay gợi ý dựa trên các tin nhắn gần đây và đưa ra lời chào tự nhiên khi bạn bắt đầu cuộc trò chuyện mới.",
        },
      ],
    },
  },
  "1.0.19": {
    es: {
      summary:
        "Navegación más clara en todo ZunoAI: Temas ahora es Cursos, Chats ahora es Mensajes, y Free Talk y Notificaciones están más limpios.",
      highlights: [
        {
          title: "Temas ahora es Cursos",
          description:
            "Las rutas guiadas ahora usan Cursos de forma consistente en el menú lateral, la biblioteca y las sesiones.",
        },
        {
          title: "Chats ahora es Mensajes",
          description:
            "Tu centro de mensajería ahora es Mensajes con una pestaña Todos junto a Amigos IA y Personas.",
        },
        {
          title: "Free Talk y Notificaciones más limpios",
          description:
            "Nombre consistente para Free Talk, botón Nueva sesión más directo en el menú y encabezado de Notificaciones más simple.",
        },
      ],
    },
    fr: {
      summary:
        "Navigation plus claire dans toute l’app : Thèmes devient Cours, Chats devient Messages, et Free Talk et Notifications sont plus épurés.",
      highlights: [
        {
          title: "Thèmes devient Cours",
          description:
            "Les parcours guidés utilisent désormais Cours de façon cohérente dans le menu, la bibliothèque et les sessions.",
        },
        {
          title: "Chats devient Messages",
          description:
            "Votre espace de messagerie devient Messages avec un onglet Tous aux côtés d’Amis IA et Personnes.",
        },
        {
          title: "Free Talk et Notifications plus épurés",
          description:
            "Intitulé Free Talk harmonisé, bouton Nouvelle session plus concis dans le menu et en-tête Notifications simplifié.",
        },
      ],
    },
    de: {
      summary:
        "Klarere Navigation in der gesamten App: Themen heißt jetzt Kurse, Chats heißt jetzt Nachrichten, und Free Talk sowie Benachrichtigungen sind aufgeräumter.",
      highlights: [
        {
          title: "Themen heißt jetzt Kurse",
          description:
            "Geführte Lernpfade nutzen jetzt durchgehend Kurse in der Seitenleiste, der Bibliothek und den Sitzungen.",
        },
        {
          title: "Chats heißt jetzt Nachrichten",
          description:
            "Dein Nachrichtenbereich heißt jetzt Nachrichten mit dem Tab Alle neben KI-Freunde und Personen.",
        },
        {
          title: "Aufgeräumteres Free Talk & Benachrichtigungen",
          description:
            "Einheitliche Free-Talk-Bezeichnungen, ein kürzerer Neue-Sitzung-Button im Menü und eine schlichtere Benachrichtigungsleiste.",
        },
      ],
    },
    it: {
      summary:
        "Navigazione più chiara in tutta l’app: Temi diventa Corsi, Chat diventa Messaggi, e Free Talk e Notifiche sono più puliti.",
      highlights: [
        {
          title: "Temi diventa Corsi",
          description:
            "I percorsi guidati ora usano Corsi in modo coerente nel menu laterale, nella libreria e nelle sessioni.",
        },
        {
          title: "Chat diventa Messaggi",
          description:
            "La tua area messaggi ora si chiama Messaggi con una scheda Tutti accanto ad Amici IA e Persone.",
        },
        {
          title: "Free Talk e Notifiche più puliti",
          description:
            "Nome coerente per Free Talk, pulsante Nuova sessione più diretto nel menu e intestazione Notifiche più semplice.",
        },
      ],
    },
    pt: {
      summary:
        "Navegação mais clara em todo o app: Tópicos agora é Cursos, Conversas agora é Mensagens, e Free Talk e Notificações estão mais limpos.",
      highlights: [
        {
          title: "Tópicos agora é Cursos",
          description:
            "As trilhas guiadas agora usam Cursos de forma consistente no menu lateral, na biblioteca e nas sessões.",
        },
        {
          title: "Conversas agora é Mensagens",
          description:
            "Sua central de mensagens agora é Mensagens com uma aba Todos junto de Amigos IA e Pessoas.",
        },
        {
          title: "Free Talk e Notificações mais limpos",
          description:
            "Padronização de Free Talk, botão Nova sessão mais direto no menu e cabeçalho de Notificações mais simples.",
        },
      ],
    },
    nl: {
      summary:
        "Duidelijkere navigatie in de hele app: Onderwerpen heet nu Cursussen, Chats heet nu Berichten, en Free Talk en Meldingen zijn opgeruimder.",
      highlights: [
        {
          title: "Onderwerpen heet nu Cursussen",
          description:
            "Begeleide leerpaden gebruiken nu overal Cursussen in het zijmenu, de bibliotheek en sessies.",
        },
        {
          title: "Chats heet nu Berichten",
          description:
            "Je berichtenoverzicht heet nu Berichten met een tabblad Alles naast AI-vrienden en Mensen.",
        },
        {
          title: "Opgeruimdere Free Talk en Meldingen",
          description:
            "Consistente Free Talk-benaming, een kortere Nieuwe sessie-knop in het menu en een eenvoudigere koptekst bij Meldingen.",
        },
      ],
    },
    pl: {
      summary:
        "Przejrzystsza nawigacja w całej aplikacji: Tematy to teraz Kursy, Czaty to teraz Wiadomości, a Free Talk i Powiadomienia są bardziej uporządkowane.",
      highlights: [
        {
          title: "Tematy to teraz Kursy",
          description:
            "Ścieżki nauki z przewodnikiem używają teraz spójnie nazwy Kursy w menu bocznym, bibliotece i sesjach.",
        },
        {
          title: "Czaty to teraz Wiadomości",
          description:
            "Twoje centrum wiadomości nazywa się teraz Wiadomości i ma kartę Wszystkie obok Znajomych AI oraz Osób.",
        },
        {
          title: "Czystszy Free Talk i Powiadomienia",
          description:
            "Spójne nazewnictwo Free Talk, krótszy przycisk Nowa sesja w menu oraz prostszy nagłówek Powiadomień.",
        },
      ],
    },
    zh: {
      summary:
        "全应用导航更清晰：“主题”更名为“课程”，“聊天”更名为“消息”，自由对话与通知栏也更简洁。",
      highlights: [
        {
          title: "“主题”现已更名为“课程”",
          description:
            "引导式学习路径在侧边栏、课程库和练习页面中统一使用“课程”。",
        },
        {
          title: "“聊天”现已更名为“消息”",
          description:
            "消息中心现为“消息”，并提供“全部”标签页与“AI 好友”“用户”并列。",
        },
        {
          title: "更简洁的自由对话与通知页面",
          description:
            "统一自由对话标签，侧边栏新增更简短的“新会话”按钮，并精简通知页顶部栏。",
        },
      ],
    },
    hi: {
      summary:
        "पूरे ऐप में अधिक स्पष्ट नेविगेशन: टॉपिक्स अब कोर्सेस हैं, चैट्स अब संदेश हैं, और फ्री टॉक व सूचनाएँ अधिक साफ-सुथरी हैं।",
      highlights: [
        {
          title: "टॉपिक्स अब कोर्सेस हैं",
          description:
            "गाइडेड लर्निंग पाथ अब साइडबार, लाइब्रेरी और सेशन स्क्रीन में हर जगह कोर्सेस के रूप में दिखते हैं।",
        },
        {
          title: "चैट्स अब संदेश हैं",
          description:
            "आपका मैसेजिंग हब अब संदेश है, जिसमें एआई मित्र और लोगों के साथ एक नया सभी टैब है।",
        },
        {
          title: "अधिक साफ फ्री टॉक और सूचनाएँ",
          description:
            "फ्री टॉक का एकसमान नाम, मेन्यू में छोटा नया सेशन बटन और सरल सूचना हेडर।",
        },
      ],
    },
    ar: {
      summary:
        "تنقل أوضح في جميع أنحاء التطبيق: أصبحت المواضيع الآن دورات، وأصبحت المحادثات رسائل، مع تحسين مظهر التحدث الحر والإشعارات.",
      highlights: [
        {
          title: "أصبحت المواضيع الآن دورات",
          description:
            "تستخدم مسارات التعلم الموجهة الآن اسم الدورات بشكل موحد في القائمة الجانبية والمكتبة والجلسات.",
        },
        {
          title: "أصبحت المحادثات الآن رسائل",
          description:
            "أصبح مركز المراسلة الآن الرسائل مع تبويب الكل إلى جانب أصدقاء الذكاء الاصطناعي والأشخاص.",
        },
        {
          title: "تحسين التحدث الحر والإشعارات",
          description:
            "تسمية موحدة للتحدث الحر، وزر جلسة جديدة أكثر اختصارًا في القائمة، وترويسة أبسط للإشعارات.",
        },
      ],
    },
    ru: {
      summary:
        "Более понятная навигация по всему приложению: «Темы» стали «Курсами», «Чаты» — «Сообщениями», а Free Talk и «Уведомления» стали аккуратнее.",
      highlights: [
        {
          title: "«Темы» теперь называются «Курсы»",
          description:
            "Пошаговые программы обучения теперь единообразно называются «Курсы» в боковом меню, библиотеке и на экранах занятий.",
        },
        {
          title: "«Чаты» теперь называются «Сообщения»",
          description:
            "Раздел переписки стал «Сообщениями» с общей вкладкой «Все» рядом с ИИ-друзьями и людьми.",
        },
        {
          title: "Более чистые Free Talk и «Уведомления»",
          description:
            "Единообразное название Free Talk, компактная кнопка «Новая сессия» в меню и упрощённый заголовок уведомлений.",
        },
      ],
    },
    id: {
      summary:
        "Navigasi lebih jelas di seluruh aplikasi: Topik kini menjadi Kursus, Obrolan menjadi Pesan, serta tampilan Free Talk dan Notifikasi lebih rapi.",
      highlights: [
        {
          title: "Topik kini menjadi Kursus",
          description:
            "Jalur belajar terpandu kini konsisten menggunakan Kursus di menu samping, pustaka, dan layar sesi.",
        },
        {
          title: "Obrolan kini menjadi Pesan",
          description:
            "Pusat pesan Anda kini bernama Pesan dengan tab Semua di samping Teman AI dan Orang.",
        },
        {
          title: "Free Talk & Notifikasi lebih bersih",
          description:
            "Penamaan Free Talk yang konsisten, tombol Sesi baru yang lebih ringkas di menu, dan header Notifikasi yang lebih sederhana.",
        },
      ],
    },
    ja: {
      summary:
        "ZunoAI全体のナビゲーションをより分かりやすく改善：「トピック」を「コース」、「チャット」を「メッセージ」に変更し、フリートークと通知もすっきりさせました。",
      highlights: [
        {
          title: "「トピック」が「コース」に",
          description:
            "ガイド付き学習パスをサイドバー、ライブラリ、セッション画面全体で「コース」に統一しました。",
        },
        {
          title: "「チャット」が「メッセージ」に",
          description:
            "メッセージ画面を「メッセージ」に改称し、AIフレンドやユーザーと並んで「すべて」タブを追加しました。",
        },
        {
          title: "フリートークと通知をよりシンプルに",
          description:
            "フリートーク表記を統一し、メニューに簡潔な「新しいセッション」ボタンを配置、通知ヘッダーも整理しました。",
        },
      ],
    },
    ko: {
      summary:
        "앱 전반의 탐색이 더 명확해졌습니다: 주제가 코스로, 채팅이 메시지로 변경되었고 프리토크와 알림 화면도 깔끔해졌습니다.",
      highlights: [
        {
          title: "주제가 코스로 변경됨",
          description:
            "가이드 학습 경로가 사이드바, 라이브러리, 세션 화면 전반에서 일관되게 코스로 표시됩니다.",
        },
        {
          title: "채팅이 메시지로 변경됨",
          description:
            "메시지 허브 이름이 메시지로 바뀌었으며 AI 친구 및 사람 탭과 함께 전체 탭이 제공됩니다.",
        },
        {
          title: "더 깔끔한 프리토크 및 알림",
          description:
            "일관된 프리토크 표기, 사이드바의 간결한 새 세션 버튼, 그리고 단순해진 알림 헤더를 적용했습니다.",
        },
      ],
    },
    tr: {
      summary:
        "Uygulama genelinde daha net gezinme: Konular artık Kurslar, Sohbetler artık Mesajlar oldu; Free Talk ve Bildirimler sadeleştirildi.",
      highlights: [
        {
          title: "Konular artık Kurslar",
          description:
            "Rehberli öğrenme yolları yan menüde, kitaplıkta ve oturum ekranlarında tutarlı biçimde Kurslar olarak adlandırılıyor.",
        },
        {
          title: "Sohbetler artık Mesajlar",
          description:
            "Mesajlaşma merkeziniz artık Yapay Zeka Arkadaşları ve Kişiler yanında Tümü sekmesiyle Mesajlar adını taşıyor.",
        },
        {
          title: "Daha sade Free Talk ve Bildirimler",
          description:
            "Tutarlı Free Talk etiketleri, menüde daha kısa Yeni oturum düğmesi ve sadeleştirilmiş Bildirimler başlığı.",
        },
      ],
    },
    vi: {
      summary:
        "Điều hướng rõ ràng hơn trên toàn ứng dụng: Chủ đề đổi thành Khóa học, Trò chuyện đổi thành Tin nhắn, cùng giao diện Free Talk và Thông báo gọn gàng hơn.",
      highlights: [
        {
          title: "Chủ đề nay là Khóa học",
          description:
            "Các lộ trình học có hướng dẫn nay thống nhất dùng tên Khóa học ở thanh bên, thư viện và màn hình buổi học.",
        },
        {
          title: "Trò chuyện nay là Tin nhắn",
          description:
            "Trung tâm nhắn tin nay là Tin nhắn với tab Tất cả bên cạnh Bạn bè AI và Mọi người.",
        },
        {
          title: "Free Talk & Thông báo gọn gàng hơn",
          description:
            "Tên gọi Free Talk nhất quán, nút Phiên mới ngắn gọn hơn trong menu và tiêu đề Thông báo tinh giản hơn.",
        },
      ],
    },
  },
  "1.0.18": {
    es: {
      summary:
        "Lecciones de temas interactivas rediseñadas guiadas por ZunoAI, pausa y repetición inteligente al cambiar de app y exploración más limpia.",
      highlights: [
        {
          title: "Sesiones de temas rediseñadas",
          description:
            "Indicaciones paso a paso más claras para hablar, escuchar y escribir guiadas por ZunoAI para que siempre sepas qué hacer.",
        },
        {
          title: "Pausa y repetición inteligente al cambiar de app",
          description:
            "Cambiar de app en mitad de una lección la pausa automáticamente, y al tocar Continuar se repite la frase actual.",
        },
        {
          title: "Exploración simplificada de Temas y Juegos de rol",
          description:
            "Búsqueda más limpia a ancho completo y tarjetas de detalle de lección renovadas para navegar más rápido.",
        },
      ],
    },
    fr: {
      summary:
        "Leçons thématiques interactives repensées et guidées par ZunoAI, pause et réécoute intelligentes au changement d’app, et découverte plus épurée.",
      highlights: [
        {
          title: "Sessions thématiques repensées",
          description:
            "Des consignes étape par étape plus claires pour parler, écouter et écrire avec ZunoAI afin de toujours savoir quoi faire.",
        },
        {
          title: "Pause et réécoute intelligentes",
          description:
            "Quitter l’application en pleine leçon met automatiquement en pause, et Continuer rejoue la phrase en cours.",
        },
        {
          title: "Navigation simplifiée dans Thèmes et Jeux de rôle",
          description:
            "Barre de recherche pleine largeur plus nette et cartes de leçons affinées pour naviguer plus vite.",
        },
      ],
    },
    de: {
      summary:
        "Neu gestaltete interaktive Themenlektionen mit ZunoAI, intelligentes Pausieren & Wiederholen beim App-Wechsel und übersichtlicheres Entdecken.",
      highlights: [
        {
          title: "Neu gestaltete Themensitzungen",
          description:
            "Klarere Schritt-für-Schritt-Anweisungen zum Sprechen, Hören und Schreiben mit ZunoAI, damit du immer weißt, was als Nächstes kommt.",
        },
        {
          title: "Intelligente Pause & Wiederholung beim App-Wechsel",
          description:
            "Beim Wechseln der App pausiert die Lektion automatisch, und ein Tipp auf Weiter spielt den aktuellen Satz erneut ab.",
        },
        {
          title: "Übersichtlicheres Stöbern in Themen & Rollenspielen",
          description:
            "Klare Suche über die volle Breite und verfeinerte Lektionskarten für schnellere Navigation.",
        },
      ],
    },
    it: {
      summary:
        "Lezioni interattive sui temi riprogettate con ZunoAI, pausa e riascolto intelligenti al cambio app e ricerca più pulita.",
      highlights: [
        {
          title: "Sessioni tematiche riprogettate",
          description:
            "Istruzioni passo passo più chiare per parlare, ascoltare e scrivere guidate da ZunoAI, così sai sempre cosa fare.",
        },
        {
          title: "Pausa e riascolto intelligenti al cambio app",
          description:
            "Cambiare app durante una lezione la mette automaticamente in pausa e toccare Continua ripete la frase attuale.",
        },
        {
          title: "Esplorazione semplificata di Temi e Giochi di ruolo",
          description:
            "Ricerca a tutta larghezza più pulita e schede di dettaglio delle lezioni rifinite per navigare più velocemente.",
        },
      ],
    },
    pt: {
      summary:
        "Lições de tópicos interativas redesenhadas com ZunoAI, pausa e repetição inteligentes ao trocar de app e busca mais limpa.",
      highlights: [
        {
          title: "Sessões de tópicos redesenhadas",
          description:
            "Instruções passo a passo mais claras para falar, ouvir e escrever guiadas pela ZunoAI para você sempre saber o próximo passo.",
        },
        {
          title: "Pausa e repetição inteligentes ao trocar de app",
          description:
            "Trocar de app no meio da lição pausa automaticamente, e tocar em Continuar repete a frase atual.",
        },
        {
          title: "Exploração simplificada de Tópicos e Simulações",
          description:
            "Busca mais limpa em largura total e cartões de detalhes de lição aprimorados para navegar mais rápido.",
        },
      ],
    },
    nl: {
      summary:
        "Vernieuwde interactieve onderwerplessen begeleid door ZunoAI, slim pauzeren en herhalen bij wisselen van app en overzichtelijker zoeken.",
      highlights: [
        {
          title: "Vernieuwde onderwerpsessies",
          description:
            "Duidelijkere stapsgewijze spreek-, luister- en schrijfopdrachten met ZunoAI zodat je altijd weet wat de volgende stap is.",
        },
        {
          title: "Slim pauzeren en herhalen bij app-wissel",
          description:
            "Wisselen van app pauzeert je les automatisch, en tikken op Doorgaan herhaalt de huidige zin zodat je de draad niet kwijtraakt.",
        },
        {
          title: "Overzichtelijker bladeren in Onderwerpen en Rollenspellen",
          description:
            "Strakkere zoekbalk over de volledige breedte en verfijnde leskaarten voor snellere navigatie.",
        },
      ],
    },
    pl: {
      summary:
        "Odświeżone interaktywne lekcje tematyczne z ZunoAI, inteligentna pauza i powtórka po przełączeniu aplikacji oraz czytelniejsze przeglądanie.",
      highlights: [
        {
          title: "Odświeżone sesje tematyczne",
          description:
            "Jaśniejsze wskazówki krok po kroku do mówienia, słuchania i pisania z ZunoAI, dzięki którym zawsze wiesz, co robić dalej.",
        },
        {
          title: "Inteligentna pauza i powtórka po zmianie aplikacji",
          description:
            "Przełączenie aplikacji w trakcie lekcji automatycznie ją wstrzymuje, a kliknięcie Kontynuuj odtwarza ponownie bieżącą frazę.",
        },
        {
          title: "Uproszczone przeglądanie Tematów i Scenek",
          description:
            "Czytelniejsze wyszukiwanie na pełną szerokość i dopracowane karty szczegółów lekcji.",
        },
      ],
    },
    zh: {
      summary:
        "由 ZunoAI 引导的全新互动主题课程、切出应用时的智能暂停与重播，以及更清爽的发现页体验。",
      highlights: [
        {
          title: "全新设计的主题课程",
          description:
            "由 ZunoAI 引导的更清晰分步口语、听力与书写提示，让你随时明确下一步该做什么。",
        },
        {
          title: "切换应用智能暂停与重播",
          description:
            "课中切换应用会自动暂停，点击继续后会重新播放当前句子，不再丢失进度。",
        },
        {
          title: "更简洁的主题与角色扮演浏览页",
          description:
            "更清爽的全宽搜索栏与优化后的课程详情卡片，浏览更高效。",
        },
      ],
    },
    hi: {
      summary:
        "ZunoAI के मार्गदर्शन में नए इंटरैक्टिव टॉपिक पाठ, ऐप बदलने पर स्मार्ट पॉज़ व रीप्ले, और अधिक साफ खोज अनुभव।",
      highlights: [
        {
          title: "नए डिज़ाइन वाले टॉपिक सत्र",
          description:
            "ZunoAI के साथ बोलने, सुनने और लिखने के स्पष्ट चरण-दर-चरण संकेत ताकि आपको हमेशा पता रहे आगे क्या करना है।",
        },
        {
          title: "ऐप बदलने पर स्मार्ट पॉज़ और रीप्ले",
          description:
            "पाठ के बीच ऐप बदलने पर यह अपने-आप रुक जाता है, और जारी रखें दबाने पर वर्तमान वाक्य फिर से सुनाया जाता है।",
        },
        {
          title: "सरल टॉपिक और रोलप्ले ब्राउज़िंग",
          description:
            "तेज़ नेविगेशन के लिए साफ फुल-विड्थ सर्च और बेहतर पाठ विवरण कार्ड।",
        },
      ],
    },
    ar: {
      summary:
        "دروس مواضيع تفاعلية معاد تصميمها بإرشاد ZunoAI، وإيقاف مؤقت وإعادة تشغيل ذكية عند تبديل التطبيقات، وتصفح أكثر سلاسة.",
      highlights: [
        {
          title: "جلسات مواضيع بتصميم جديد",
          description:
            "إرشادات أوضح خطوة بخطوة للتحدث والاستماع والكتابة بقيادة ZunoAI حتى تعرف دائماً خطوتك التالية.",
        },
        {
          title: "إيقاف مؤقت وإعادة تشغيل ذكية عند تبديل التطبيقات",
          description:
            "تبديل التطبيق أثناء الدرس يوقفه تلقائياً، والضغط على متابعة يعيد تشغيل العبارة الحالية.",
        },
        {
          title: "تصفح مبسّط للمواضيع وتمثيل الأدوار",
          description:
            "بحث أكثر وضوحاً بعرض كامل وبطاقات تفاصيل دروس محسّنة لتنقل أسرع.",
        },
      ],
    },
    ru: {
      summary:
        "Обновлённые интерактивные уроки по темам с ZunoAI, умная пауза и повтор при переключении приложений и более чистый поиск.",
      highlights: [
        {
          title: "Обновлённые сессии по темам",
          description:
            "Более понятные пошаговые подсказки для речи, аудирования и письма с ZunoAI — вы всегда знаете, что делать дальше.",
        },
        {
          title: "Умная пауза и повтор при смене приложения",
          description:
            "Переключение приложения во время урока автоматически ставит его на паузу, а кнопка «Продолжить» повторяет текущую фразу.",
        },
        {
          title: "Упрощённый просмотр тем и ролевых игр",
          description:
            "Удобный поиск во всю ширину и обновлённые карточки уроков для быстрой навигации.",
        },
      ],
    },
    id: {
      summary:
        "Pelajaran topik interaktif yang didesain ulang bersama ZunoAI, jeda & putar ulang pintar saat berpindah aplikasi, serta pencarian lebih bersih.",
      highlights: [
        {
          title: "Sesi topik yang didesain ulang",
          description:
            "Panduan langkah demi langkah berbicara, mendengarkan, dan menulis yang lebih jelas bersama ZunoAI agar kamu selalu tahu langkah berikutnya.",
        },
        {
          title: "Jeda & putar ulang pintar saat pindah aplikasi",
          description:
            "Berpindah aplikasi di tengah pelajaran otomatis menjeda, dan mengetuk Lanjutkan akan memutar ulang frasa saat ini.",
        },
        {
          title: "Penjelajahan Topik & Bermain Peran lebih ringkas",
          description:
            "Pencarian lebar penuh yang lebih rapi dan kartu detail pelajaran yang disempurnakan untuk navigasi lebih cepat.",
        },
      ],
    },
    ja: {
      summary:
        "ZunoAI が案内する刷新されたトピックレッスン、アプリ切替時のスマート一時停止＆再生、より見やすい探索画面。",
      highlights: [
        {
          title: "トピックセッションを刷新",
          description:
            "ZunoAI の案内で話す・聞く・書くのステップがより明確になり、次にすべきことがひと目で分かります。",
        },
        {
          title: "アプリ切替時のスマート一時停止と再再生",
          description:
            "レッスン中に別アプリへ切り替えると自動で一時停止し、「続ける」を押すと現在のフレーズをもう一度再生します。",
        },
        {
          title: "トピック＆ロールプレイの閲覧をシンプルに",
          description:
            "すっきりした全幅検索と洗練されたレッスン詳細カードで、より素早く探せます。",
        },
      ],
    },
    ko: {
      summary:
        "ZunoAI가 안내하는 새로워진 토픽 레슨, 앱 전환 시 스마트 일시정지 및 다시 듣기, 더 깔끔해진 탐색 화면.",
      highlights: [
        {
          title: "새로워진 토픽 세션",
          description:
            "ZunoAI의 안내로 말하기·듣기·쓰기 단계가 더 명확해져 다음에 무엇을 해야 할지 바로 알 수 있습니다.",
        },
        {
          title: "앱 전환 시 스마트 일시정지 및 다시 듣기",
          description:
            "레슨 중 다른 앱으로 전환하면 자동으로 일시정지되며, 계속하기를 누르면 현재 문장을 다시 들려줍니다.",
        },
        {
          title: "더 간결해진 토픽 및 롤플레이 탐색",
          description:
            "깔끔한 전체 너비 검색과 다듬어진 레슨 상세 카드로 더 빠르게 이동할 수 있습니다.",
        },
      ],
    },
    tr: {
      summary:
        "ZunoAI rehberliğinde yenilenen etkileşimli konu dersleri, uygulama değiştirince akıllı duraklatma ve tekrar, daha sade keşif deneyimi.",
      highlights: [
        {
          title: "Yenilenen konu oturumları",
          description:
            "ZunoAI eşliğinde konuşma, dinleme ve yazma adımları artık çok daha net; sıradaki adımı her zaman bilirsiniz.",
        },
        {
          title: "Uygulama geçişinde akıllı duraklatma ve tekrar",
          description:
            "Ders sırasında başka uygulamaya geçtiğinizde otomatik duraklatılır, Devam Et dediğinizde mevcut cümle yeniden oynatılır.",
        },
        {
          title: "Sadeleştirilmiş Konular ve Rol Yapma ekranları",
          description:
            "Daha temiz tam genişlikte arama ve hızlı gezinme için yenilenen ders kartları.",
        },
      ],
    },
    vi: {
      summary:
        "Bài học chủ đề tương tác thiết kế mới cùng ZunoAI, tạm dừng & phát lại thông minh khi chuyển ứng dụng và duyệt nội dung gọn gàng hơn.",
      highlights: [
        {
          title: "Phiên học chủ đề thiết kế mới",
          description:
            "Hướng dẫn từng bước nói, nghe và viết rõ ràng hơn cùng ZunoAI giúp bạn luôn biết cần làm gì tiếp theo.",
        },
        {
          title: "Tạm dừng & phát lại thông minh khi chuyển ứng dụng",
          description:
            "Chuyển ứng dụng giữa bài học sẽ tự động tạm dừng, và nhấn Tiếp tục sẽ phát lại câu hiện tại để bạn không bị mất nhịp.",
        },
        {
          title: "Duyệt Chủ đề & Nhập vai tinh gọn hơn",
          description:
            "Thanh tìm kiếm toàn chiều rộng gọn gàng và thẻ chi tiết bài học sắc nét giúp điều hướng nhanh hơn.",
        },
      ],
    },
  },
  "1.0.17": {
    es: {
      summary:
        "9 nuevos idiomas de interfaz globales, incluidos chino y árabe (con diseño RTL completo), además de una persistencia sólida del idioma de la app.",
      highlights: [
        {
          title: "9 nuevos idiomas de interfaz",
          description:
            "Menús y notificaciones completos en chino, hindi, árabe, ruso, indonesio, japonés, coreano, turco y vietnamita.",
        },
        {
          title: "Diseño de derecha a izquierda (RTL) para árabe",
          description:
            "Al cambiar a árabe, la navegación, las filas y los iconos direccionales se adaptan con limpieza en toda la app.",
        },
        {
          title: "El idioma de la app se guarda de forma fiable",
          description:
            "Tu idioma seleccionado se mantiene tras reiniciar y actualizar desde Play Store, con detección precisa en Android 13+.",
        },
      ],
    },
    fr: {
      summary:
        "9 nouvelles langues d’interface, dont le chinois et l’arabe (avec mise en page RTL complète), plus une persistance fiable de la langue de l’application.",
      highlights: [
        {
          title: "9 nouvelles langues d’interface",
          description:
            "Menus et notifications complets en chinois, hindi, arabe, russe, indonésien, japonais, coréen, turc et vietnamien.",
        },
        {
          title: "Mise en page de droite à gauche (RTL) pour l’arabe",
          description:
            "Passer en arabe adapte proprement la navigation, les lignes et les icônes directionnelles dans toute l’application.",
        },
        {
          title: "Persistance fiable de la langue",
          description:
            "La langue choisie reste enregistrée après redémarrage et mise à jour sur le Play Store, avec détection précise sur Android 13+.",
        },
      ],
    },
    de: {
      summary:
        "9 neue globale UI-Sprachen, darunter Chinesisch und Arabisch (mit vollständigem RTL-Layout), sowie zuverlässige Speicherung der App-Sprache.",
      highlights: [
        {
          title: "9 neue globale UI-Sprachen",
          description:
            "Vollständige Menüs und Benachrichtigungen auf Chinesisch, Hindi, Arabisch, Russisch, Indonesisch, Japanisch, Koreanisch, Türkisch und Vietnamesisch.",
        },
        {
          title: "Rechts-nach-links-Layout (RTL) für Arabisch",
          description:
            "Beim Wechsel auf Arabisch werden Navigation, Zeilen und Richtungssymbole in der gesamten App sauber gespiegelt.",
        },
        {
          title: "Zuverlässige Speicherung der App-Sprache",
          description:
            "Deine gewählte App-Sprache bleibt nach Neustarts und Play-Store-Updates erhalten – mit präziser Gerätespracherkennung ab Android 13.",
        },
      ],
    },
    it: {
      summary:
        "9 nuove lingue di interfaccia globali, tra cui cinese e arabo (con layout RTL completo), oltre a una persistenza affidabile della lingua dell’app.",
      highlights: [
        {
          title: "9 nuove lingue di interfaccia",
          description:
            "Menu e notifiche completi in cinese, hindi, arabo, russo, indonesiano, giapponese, coreano, turco e vietnamita.",
        },
        {
          title: "Layout da destra a sinistra (RTL) per l’arabo",
          description:
            "Passando all’arabo, navigazione, righe e icone direzionali si adattano in modo pulito in tutta l’app.",
        },
        {
          title: "Salvataggio affidabile della lingua dell’app",
          description:
            "La lingua scelta resta salvata dopo riavvii e installazioni dal Play Store, con rilevamento preciso su Android 13+.",
        },
      ],
    },
    pt: {
      summary:
        "9 novos idiomas globais de interface, incluindo chinês e árabe (com layout RTL completo), além de persistência confiável do idioma do app.",
      highlights: [
        {
          title: "9 novos idiomas globais de interface",
          description:
            "Menus e notificações completos em chinês, hindi, árabe, russo, indonésio, japonês, coreano, turco e vietnamita.",
        },
        {
          title: "Layout da direita para a esquerda (RTL) para árabe",
          description:
            "Ao mudar para árabe, a navegação, as linhas e os ícones direcionais são espelhados com clareza em todo o app.",
        },
        {
          title: "Idioma do app salvo de forma confiável",
          description:
            "O idioma escolhido permanece salvo após reinicializações e instalações da Play Store, com detecção precisa no Android 13+.",
        },
      ],
    },
    nl: {
      summary:
        "9 nieuwe globale UI-talen waaronder Chinees en Arabisch (met volledige RTL-lay-out), plus betrouwbare opslag van de app-taal.",
      highlights: [
        {
          title: "9 nieuwe globale UI-talen",
          description:
            "Volledige menu’s en meldingen in het Chinees, Hindi, Arabisch, Russisch, Indonesisch, Japans, Koreaans, Turks en Vietnamees.",
        },
        {
          title: "Rechts-naar-links-lay-out (RTL) voor Arabisch",
          description:
            "Overschakelen naar Arabisch spiegelt navigatie, rijen en richtingsiconen netjes door de hele app.",
        },
        {
          title: "App-taal blijft betrouwbaar bewaard",
          description:
            "Je gekozen app-taal blijft behouden na herstart en Play Store-updates, met nauwkeurige apparaattaalherkenning op Android 13+.",
        },
      ],
    },
    pl: {
      summary:
        "9 nowych globalnych języków interfejsu, w tym chiński i arabski (z pełnym układem RTL), oraz niezawodne zapamiętywanie języka aplikacji.",
      highlights: [
        {
          title: "9 nowych języków interfejsu",
          description:
            "Pełne menu i powiadomienia po chińsku, hindi, arabsku, rosyjsku, indonezyjsku, japońsku, koreańsku, turecku i wietnamsku.",
        },
        {
          title: "Układ od prawej do lewej (RTL) dla arabskiego",
          description:
            "Przełączenie na arabski poprawnie odzwierciedla nawigację, wiersze i ikony kierunkowe w całej aplikacji.",
        },
        {
          title: "Niezawodne zapisywanie języka aplikacji",
          description:
            "Wybrany język aplikacji zachowuje się po ponownym uruchomieniu i aktualizacjach ze Sklepu Play, z dokładnym wykrywaniem na Androidzie 13+.",
        },
      ],
    },
    zh: {
      summary:
        "新增 9 种全球界面语言，包括中文和阿拉伯语（完整 RTL 布局），并大幅提升应用语言设置的持久性。",
      highlights: [
        {
          title: "新增 9 种全球界面语言",
          description:
            "全面支持中文、印地语、阿拉伯语、俄语、印尼语、日语、韩语、土耳其语和越南语的菜单与通知。",
        },
        {
          title: "阿拉伯语从右到左（RTL）布局",
          description:
            "切换到阿拉伯语后，整个应用的导航、列表行和方向图标都会自动镜像排版。",
        },
        {
          title: "应用语言可靠持久保存",
          description:
            "所选应用语言在重启和 Play 商店更新后都能稳定保留，并在 Android 13+ 上精准匹配系统语言。",
        },
      ],
    },
    hi: {
      summary:
        "चीनी और अरबी (पूर्ण RTL लेआउट के साथ) सहित 9 नई वैश्विक UI भाषाएँ, और ऐप भाषा का विश्वसनीय संरक्षण।",
      highlights: [
        {
          title: "9 नई वैश्विक UI भाषाएँ",
          description:
            "चीनी, हिंदी, अरबी, रूसी, इंडोनेशियाई, जापानी, कोरियाई, तुर्की और वियतनामी में संपूर्ण ऐप मेनू और सूचनाएँ।",
        },
        {
          title: "अरबी के लिए दाएँ-से-बाएँ (RTL) लेआउट",
          description:
            "अरबी चुनने पर पूरे ऐप में नेविगेशन, पंक्तियाँ और दिशात्मक आइकन साफ़-सुथरे ढंग से मिरर हो जाते हैं।",
        },
        {
          title: "ऐप भाषा अब विश्वसनीय रूप से सहेजी जाती है",
          description:
            "आपकी चुनी हुई ऐप भाषा रीस्टार्ट और Play Store इंस्टॉल के बाद भी सहेजी रहती है, Android 13+ पर सटीक मिलान के साथ।",
        },
      ],
    },
    ar: {
      summary:
        "9 لغات واجهة عالمية جديدة تشمل الصينية والعربية (مع تخطيط RTL كامل)، بالإضافة إلى حفظ موثوق للغة التطبيق.",
      highlights: [
        {
          title: "9 لغات واجهة عالمية جديدة",
          description:
            "قوائم وإشعارات كاملة بالصينية والهندية والعربية والروسية والإندونيسية واليابانية والكورية والتركية والفيتنامية.",
        },
        {
          title: "تخطيط من اليمين إلى اليسار (RTL) للعربية",
          description:
            "عند التبديل إلى العربية، تنعكس عناصر التنقل والصفوف والأيقونات الاتجاهية بسلاسة في أنحاء التطبيق.",
        },
        {
          title: "حفظ موثوق للغة التطبيق",
          description:
            "تبقى لغة التطبيق التي اخترتها محفوظة بعد إعادة التشغيل وتحديثات متجر Play، مع مطابقة دقيقة على Android 13+.",
        },
      ],
    },
    ru: {
      summary:
        "9 новых языков интерфейса, включая китайский и арабский (с полной поддержкой RTL), и надёжное сохранение языка приложения.",
      highlights: [
        {
          title: "9 новых языков интерфейса",
          description:
            "Полная локализация меню и уведомлений на китайском, хинди, арабском, русском, индонезийском, японском, корейском, турецком и вьетнамском.",
        },
        {
          title: "Интерфейс справа налево (RTL) для арабского",
          description:
            "При выборе арабского языка навигация, строки и направленные значки корректно отражаются по всему приложению.",
        },
        {
          title: "Надёжное сохранение языка приложения",
          description:
            "Выбранный язык сохраняется после перезапусков и обновлений из Play Маркета, с точным определением языка устройства на Android 13+.",
        },
      ],
    },
    id: {
      summary:
        "9 bahasa antarmuka global baru termasuk Mandarin & Arab (dengan tata letak RTL penuh), serta penyimpanan bahasa aplikasi yang andal.",
      highlights: [
        {
          title: "9 bahasa antarmuka global baru",
          description:
            "Menu dan notifikasi lengkap dalam bahasa Mandarin, Hindi, Arab, Rusia, Indonesia, Jepang, Korea, Turki, dan Vietnam.",
        },
        {
          title: "Tata letak kanan-ke-kiri (RTL) untuk bahasa Arab",
          description:
            "Beralih ke bahasa Arab kini mencerminkan navigasi, baris, dan ikon arah dengan rapi di seluruh aplikasi.",
        },
        {
          title: "Bahasa aplikasi tersimpan dengan andal",
          description:
            "Bahasa aplikasi pilihanmu tetap tersimpan setelah restart dan pembaruan Play Store, dengan pencocokan akurat di Android 13+.",
        },
      ],
    },
    ja: {
      summary:
        "中国語やアラビア語（完全なRTLレイアウト対応）を含む9つのUI言語を新搭載し、アプリ言語の保存もより確実になりました。",
      highlights: [
        {
          title: "9つの新しいUI言語に対応",
          description:
            "中国語、ヒンディー語、アラビア語、ロシア語、インドネシア語、日本語、韓国語、トルコ語、ベトナム語でメニューと通知を完全対応。",
        },
        {
          title: "アラビア語の右から左（RTL）レイアウト",
          description:
            "アラビア語に切り替えると、ナビゲーションや行、方向アイコンがアプリ全体で自然に反転表示されます。",
        },
        {
          title: "アプリ言語の保存がより確実に",
          description:
            "選択したアプリ言語は再起動やPlayストア経由の更新後も維持され、Android 13以降では端末言語も正確に一致します。",
        },
      ],
    },
    ko: {
      summary:
        "중국어와 아랍어(완전한 RTL 레이아웃 지원)를 포함한 9개의 글로벌 UI 언어 추가 및 앱 언어 설정 저장 안정화.",
      highlights: [
        {
          title: "9개의 새로운 글로벌 UI 언어",
          description:
            "중국어, 힌디어, 아랍어, 러시아어, 인도네시아어, 일본어, 한국어, 튀르키예어, 베트남어로 메뉴와 알림을 완벽 지원합니다.",
        },
        {
          title: "아랍어 오른쪽에서 왼쪽(RTL) 레이아웃",
          description:
            "아랍어로 전환하면 앱 전체의 내비게이션, 행, 방향 아이콘이 깔끔하게 반전됩니다.",
        },
        {
          title: "안정적인 앱 언어 유지",
          description:
            "선택한 앱 언어가 재시작 및 Play 스토어 설치 후에도 유지되며, Android 13+에서 기기 언어와 정확히 일치합니다.",
        },
      ],
    },
    tr: {
      summary:
        "Çince ve Arapça (tam RTL düzeniyle) dahil 9 yeni küresel arayüz dili ve güvenilir uygulama dili kaydı.",
      highlights: [
        {
          title: "9 yeni küresel arayüz dili",
          description:
            "Çince, Hintçe, Arapça, Rusça, Endonezce, Japonca, Korece, Türkçe ve Vietnamca dillerinde tam menü ve bildirim desteği.",
        },
        {
          title: "Arapça için sağdan sola (RTL) düzen",
          description:
            "Arapçaya geçildiğinde gezinme, satırlar ve yönlü simgeler uygulama genelinde düzgün şekilde aynalanır.",
        },
        {
          title: "Uygulama dili artık güvenle korunuyor",
          description:
            "Seçtiğin uygulama dili yeniden başlatmalarda ve Play Store kurulumlarında korunur; Android 13+ cihaz dilini doğru eşleştirir.",
        },
      ],
    },
    vi: {
      summary:
        "Thêm 9 ngôn ngữ giao diện toàn cầu gồm tiếng Trung và tiếng Ả Rập (hỗ trợ đầy đủ bố cục RTL), cùng khả năng lưu ngôn ngữ ứng dụng ổn định.",
      highlights: [
        {
          title: "9 ngôn ngữ giao diện mới",
          description:
            "Đầy đủ menu và thông báo bằng tiếng Trung, Hindi, Ả Rập, Nga, Indonesia, Nhật, Hàn, Thổ Nhĩ Kỳ và Việt.",
        },
        {
          title: "Bố cục phải sang trái (RTL) cho tiếng Ả Rập",
          description:
            "Chuyển sang tiếng Ả Rập sẽ tự động đảo chiều thanh điều hướng, hàng và biểu tượng chỉ hướng gọn gàng trên toàn ứng dụng.",
        },
        {
          title: "Lưu ngôn ngữ ứng dụng ổn định",
          description:
            "Ngôn ngữ bạn chọn luôn được giữ nguyên sau khi khởi động lại và cài từ Play Store, khớp chính xác ngôn ngữ máy trên Android 13+.",
        },
      ],
    },
  },
  "1.0.16": {
    es: {
      summary:
        "Actualizaciones integradas de Google Play, historial de Novedades en vivo y comprobaciones fiables del estado de actualización.",
      highlights: [
        {
          title: "Actualizaciones integradas de Google Play",
          description:
            "Actualiza ZunoAI directamente desde Ajustes → Acerca de con detección automática de tu canal de Play.",
        },
        {
          title: "Notas de versión en vivo",
          description:
            "Consulta siempre las últimas novedades y el historial de versiones directamente desde ZunoAI.",
        },
        {
          title: "Estado preciso al buscar actualizaciones",
          description:
            "Distingue claramente los problemas de conexión de tener la app al día al comprobar nuevas versiones.",
        },
      ],
    },
    fr: {
      summary:
        "Mises à jour intégrées Google Play, historique des nouveautés en direct et vérification fiable du statut de mise à jour.",
      highlights: [
        {
          title: "Mises à jour intégrées Google Play",
          description:
            "Mets à jour ZunoAI directement depuis Paramètres → À propos avec détection automatique de ton canal Play.",
        },
        {
          title: "Notes de version en direct",
          description:
            "Découvre toujours les dernières nouveautés et l’historique des versions directement dans ZunoAI.",
        },
        {
          title: "Statut de mise à jour précis",
          description:
            "Distingue clairement un problème de connexion d’une application déjà à jour lors de la vérification.",
        },
      ],
    },
    de: {
      summary:
        "Native Google-Play-In-App-Updates, aktuelle Versionshinweise und zuverlässige Update-Statusprüfungen.",
      highlights: [
        {
          title: "In-App-Updates über Google Play",
          description:
            "Aktualisiere ZunoAI direkt unter Einstellungen → Über mit automatischer Erkennung deines Play-Kanals.",
        },
        {
          title: "Live-Versionshinweise",
          description:
            "Sieh dir jederzeit die neuesten Highlights und den Versionsverlauf direkt in ZunoAI an.",
        },
        {
          title: "Genauer Update-Prüfstatus",
          description:
            "Unterscheidet klar zwischen Verbindungsproblemen und einer bereits aktuellen App-Version.",
        },
      ],
    },
    it: {
      summary:
        "Aggiornamenti in-app di Google Play, cronologia Novità dal vivo e controlli affidabili sullo stato degli aggiornamenti.",
      highlights: [
        {
          title: "Aggiornamenti in-app di Google Play",
          description:
            "Aggiorna ZunoAI direttamente da Impostazioni → Info con rilevamento automatico del tuo canale Play.",
        },
        {
          title: "Note di rilascio dal vivo",
          description:
            "Visualizza sempre le ultime novità e la cronologia delle versioni direttamente da ZunoAI.",
        },
        {
          title: "Stato di verifica preciso",
          description:
            "Distingue chiaramente i problemi di connessione dal fatto di avere già l’ultima versione.",
        },
      ],
    },
    pt: {
      summary:
        "Atualizações nativas do Google Play no app, histórico de Novidades ao vivo e verificações confiáveis de atualização.",
      highlights: [
        {
          title: "Atualizações do Google Play no app",
          description:
            "Atualize o ZunoAI direto em Configurações → Sobre com detecção automática da sua faixa na Play Store.",
        },
        {
          title: "Notas de versão ao vivo",
          description:
            "Veja sempre os últimos destaques e o histórico de versões diretamente no ZunoAI.",
        },
        {
          title: "Status preciso de verificação",
          description:
            "Diferencia claramente falhas de conexão de estar atualizado ao verificar novas versões.",
        },
      ],
    },
    nl: {
      summary:
        "In-app updates via Google Play, live release-opmerkingen en betrouwbare controle van de updatestatus.",
      highlights: [
        {
          title: "In-app Google Play-updates",
          description:
            "Werk ZunoAI rechtstreeks bij via Instellingen → Over met automatische detectie van je Play-track.",
        },
        {
          title: "Live release-opmerkingen",
          description:
            "Bekijk altijd de nieuwste verbeteringen en versiegeschiedenis rechtstreeks in ZunoAI.",
        },
        {
          title: "Nauwkeurige updatestatus",
          description:
            "Maakt duidelijk onderscheid tussen verbindingsproblemen en al up-to-date zijn.",
        },
      ],
    },
    pl: {
      summary:
        "Natywne aktualizacje Google Play w aplikacji, historia zmian na żywo i niezawodne sprawdzanie statusu aktualizacji.",
      highlights: [
        {
          title: "Aktualizacje Google Play w aplikacji",
          description:
            "Aktualizuj ZunoAI bezpośrednio w Ustawienia → O aplikacji z automatycznym wykrywaniem kanału Play.",
        },
        {
          title: "Opis zmian na żywo",
          description:
            "Zawsze przeglądaj najnowsze funkcje i historię wersji bezpośrednio w ZunoAI.",
        },
        {
          title: "Dokładny status sprawdzania",
          description:
            "Wyraźnie odróżnia problemy z połączeniem od posiadania najnowszej wersji.",
        },
      ],
    },
    zh: {
      summary:
        "原生 Google Play 应用内更新、实时版本更新日志，以及更准确的更新状态检查。",
      highlights: [
        {
          title: "Google Play 应用内更新",
          description:
            "直接在“设置 → 关于”中更新 ZunoAI，自动识别你的 Play 测试通道。",
        },
        {
          title: "实时更新日志",
          description:
            "随时在 ZunoAI 内查看最新功能亮点和历史版本记录。",
        },
        {
          title: "精准的更新检查状态",
          description:
            "检查新版本时清晰区分网络连接问题与已是最新版本。",
        },
      ],
    },
    hi: {
      summary:
        "नेटिव Google Play इन-ऐप अपडेट, लाइव 'नया क्या है' इतिहास, और विश्वसनीय अपडेट स्थिति जाँच।",
      highlights: [
        {
          title: "इन-ऐप Google Play अपडेट",
          description:
            "सेटिंग्स → परिचय से सीधे ZunoAI अपडेट करें, आपके Play ट्रैक की स्वचालित पहचान के साथ।",
        },
        {
          title: "लाइव रिलीज़ नोट्स",
          description:
            "ZunoAI में सीधे नवीनतम सुविधाएँ और संस्करण इतिहास देखें।",
        },
        {
          title: "सटीक अपडेट जाँच स्थिति",
          description:
            "नए संस्करण की जाँच करते समय कनेक्शन समस्या और अप-टू-डेट स्थिति में स्पष्ट अंतर दिखाता है।",
        },
      ],
    },
    ar: {
      summary:
        "تحديثات Google Play داخل التطبيق، وسجل المزايا الجديدة المباشر، وفحص موثوق لحالة التحديث.",
      highlights: [
        {
          title: "تحديثات Google Play داخل التطبيق",
          description:
            "حدّث ZunoAI مباشرة من الإعدادات ← حول التطبيق مع اكتشاف تلقائي لمسار Play الخاص بك.",
        },
        {
          title: "ملاحظات الإصدار المباشرة",
          description:
            "اطّلع دائمًا على أحدث المزايا وسجل الإصدارات مباشرة من ZunoAI.",
        },
        {
          title: "حالة فحص تحديثات دقيقة",
          description:
            "يميز بوضوح بين مشكلات الاتصال وكون التطبيق محدّثًا بالفعل عند التحقق من الإصدارات الجديدة.",
        },
      ],
    },
    ru: {
      summary:
        "Встроенные обновления Google Play, актуальная история изменений и точная проверка статуса обновлений.",
      highlights: [
        {
          title: "Обновления Google Play внутри приложения",
          description:
            "Обновляйте ZunoAI прямо из «Настройки → О приложении» с автоматическим определением канала Play.",
        },
        {
          title: "Актуальные заметки о выпуске",
          description:
            "Всегда просматривайте последние улучшения и историю версий прямо в ZunoAI.",
        },
        {
          title: "Точный статус проверки обновлений",
          description:
            "Чётко отличает проблемы со связью от ситуации, когда установлена последняя версия.",
        },
      ],
    },
    id: {
      summary:
        "Pembaruan dalam aplikasi Google Play, riwayat Yang Baru secara langsung, dan pemeriksaan status pembaruan yang andal.",
      highlights: [
        {
          title: "Pembaruan Google Play dalam aplikasi",
          description:
            "Perbarui ZunoAI langsung dari Pengaturan → Tentang dengan deteksi otomatis jalur Play kamu.",
        },
        {
          title: "Catatan rilis langsung",
          description:
            "Selalu lihat sorotan pembaruan terbaru dan riwayat versi langsung dari ZunoAI.",
        },
        {
          title: "Status pemeriksaan pembaruan akurat",
          description:
            "Membedakan dengan jelas antara masalah koneksi dan status sudah versi terbaru.",
        },
      ],
    },
    ja: {
      summary:
        "Google Playアプリ内アップデート、最新の更新履歴表示、より正確なアップデート確認機能を追加しました。",
      highlights: [
        {
          title: "Google Playアプリ内アップデート",
          description:
            "「設定 → アプリについて」からPlayトラックを自動判定してZunoAIを直接更新できます。",
        },
        {
          title: "最新のリリースノート表示",
          description:
            "新機能のハイライトやバージョン履歴をいつでもZunoAI内から確認できます。",
        },
        {
          title: "正確な更新確認ステータス",
          description:
            "更新確認時に通信エラーと最新バージョン利用中を明確に区別します。",
        },
      ],
    },
    ko: {
      summary:
        "Google Play 인앱 업데이트, 실시간 업데이트 내역, 정확한 업데이트 상태 확인 기능을 제공합니다.",
      highlights: [
        {
          title: "Google Play 인앱 업데이트",
          description:
            "설정 → 정보에서 Play 트랙을 자동 감지하여 ZunoAI를 바로 업데이트할 수 있습니다.",
        },
        {
          title: "실시간 릴리스 노트",
          description:
            "ZunoAI에서 최신 주요 변경 사항과 버전 기록을 언제든 확인할 수 있습니다.",
        },
        {
          title: "정확한 업데이트 확인 상태",
          description:
            "새 버전을 확인할 때 연결 문제와 최신 버전 상태를 명확히 구분합니다.",
        },
      ],
    },
    tr: {
      summary:
        "Uygulama içi Google Play güncellemeleri, canlı Yenilikler geçmişi ve güvenilir güncelleme durumu denetimi.",
      highlights: [
        {
          title: "Uygulama içi Google Play güncellemeleri",
          description:
            "Play kanalını otomatik algılayarak Ayarlar → Hakkında ekranından ZunoAI’yi doğrudan güncelle.",
        },
        {
          title: "Canlı sürüm notları",
          description:
            "En son öne çıkan yenilikleri ve sürüm geçmişini her zaman doğrudan ZunoAI’de gör.",
        },
        {
          title: "Doğru güncelleme denetimi durumu",
          description:
            "Yeni sürüm kontrolünde bağlantı sorunları ile güncel olma durumunu net biçimde ayırır.",
        },
      ],
    },
    vi: {
      summary:
        "Cập nhật trực tiếp qua Google Play trong ứng dụng, lịch sử tính năng mới trực tuyến và kiểm tra trạng thái cập nhật chính xác.",
      highlights: [
        {
          title: "Cập nhật Google Play trong ứng dụng",
          description:
            "Cập nhật ZunoAI ngay từ Cài đặt → Giới thiệu với khả năng tự nhận diện kênh Play của bạn.",
        },
        {
          title: "Ghi chú phát hành trực tuyến",
          description:
            "Luôn xem các điểm nổi bật mới nhất và lịch sử phiên bản trực tiếp trong ZunoAI.",
        },
        {
          title: "Trạng thái kiểm tra cập nhật chính xác",
          description:
            "Phân biệt rõ lỗi kết nối với trạng thái đã ở phiên bản mới nhất khi kiểm tra cập nhật.",
        },
      ],
    },
  },
  "1.0.15": {
    es: {
      summary:
        "Llamadas de voz más claras con cancelación de ruido, detección de turnos más inteligente y detección de silencio en notas de voz.",
      highlights: [
        {
          title: "Cancelación de ruido de nivel de estudio",
          description:
            "El filtrado de ruido de fondo y la cancelación de eco por hardware mantienen tu voz nítida en lugares ruidosos.",
        },
        {
          title: "Detección de turnos y audio más inteligentes",
          description:
            "Pausas más naturales en los 20 idiomas, cambio fluido entre altavoz y auriculares, y silencio sincronizado.",
        },
        {
          title: "Detección de silencio en notas de voz",
          description:
            "Detecta localmente grabaciones en silencio y ofrece un aviso claro si no se captó voz.",
        },
      ],
    },
    fr: {
      summary:
        "Appels vocaux plus clairs avec réduction du bruit, détection des tours de parole améliorée et détection de silence sur les messages vocaux.",
      highlights: [
        {
          title: "Réduction du bruit de qualité studio",
          description:
            "Le filtrage du bruit ambiant et l’annulation d’écho matérielle gardent ta voix nette dans les lieux animés.",
        },
        {
          title: "Tours de parole et routage audio optimisés",
          description:
            "Pauses plus naturelles dans les 20 langues, bascule fluide haut-parleur/casque et état muet synchronisé.",
        },
        {
          title: "Détection de silence des messages vocaux",
          description:
            "Détecte localement les enregistrements silencieux et t’avertit clairement si aucune voix n’est captée.",
        },
      ],
    },
    de: {
      summary:
        "Klarere Sprachanrufe mit Geräuschunterdrückung, smarter Sprecherwechselerkennung und Stilleerkennung für Sprachnachrichten.",
      highlights: [
        {
          title: "Geräuschunterdrückung in Studioqualität",
          description:
            "Hintergrundgeräuschfilterung und Hardware-Echokompensation halten deine Stimme auch in lauten Umgebungen klar.",
        },
        {
          title: "Smartere Sprechpausen & Audio-Routing",
          description:
            "Natürlichere Pausen in allen 20 Sprachen, sanfter Wechsel zwischen Lautsprecher und Headset sowie synchronisierte Stummschaltung.",
        },
        {
          title: "Stilleerkennung bei Sprachnachrichten",
          description:
            "Erkennt stumme Aufnahmen lokal und gibt klares Feedback, wenn keine Sprache aufgenommen wurde.",
        },
      ],
    },
    it: {
      summary:
        "Chiamate vocali più nitide con cancellazione del rumore, rilevamento dei turni più intelligente e rilevamento del silenzio nei messaggi vocali.",
      highlights: [
        {
          title: "Cancellazione del rumore di qualità studio",
          description:
            "Il filtro del rumore di fondo e la cancellazione eco hardware mantengono la tua voce nitida in ambienti rumorosi.",
        },
        {
          title: "Turni di parola e routing audio più intelligenti",
          description:
            "Pause più naturali in tutte le 20 lingue, passaggio fluido tra altoparlante e cuffie e stato muto sincronizzato.",
        },
        {
          title: "Rilevamento silenzio nelle note vocali",
          description:
            "Rileva localmente le registrazioni silenziose e avvisa chiaramente quando non viene catturata alcuna voce.",
        },
      ],
    },
    pt: {
      summary:
        "Chamadas de voz mais nítidas com cancelamento de ruído, detecção de turnos mais inteligente e detecção de silêncio em áudios.",
      highlights: [
        {
          title: "Cancelamento de ruído de estúdio",
          description:
            "Filtragem de ruído ambiente e cancelamento de eco por hardware mantêm sua voz limpa em locais barulhentos.",
        },
        {
          title: "Detecção de turnos e áudio mais inteligentes",
          description:
            "Pausas mais naturais nos 20 idiomas, troca suave entre viva-voz e fones e estado de mudo sincronizado.",
        },
        {
          title: "Detecção de silêncio em notas de voz",
          description:
            "Detecta gravações silenciosas localmente e dá aviso claro quando nenhuma fala é captada.",
        },
      ],
    },
    nl: {
      summary:
        "Helderdere spraakgesprekken met ruisonderdrukking, slimmere beurt-detectie en stiltedetectie voor spraakberichten.",
      highlights: [
        {
          title: "Ruisonderdrukking van studiokwaliteit",
          description:
            "Achtergrondruisfiltering en hardware-echo-onderdrukking houden je stem helder op drukke plekken.",
        },
        {
          title: "Slimmere beurt-detectie & audioroutering",
          description:
            "Natuurlijkere pauzes in alle 20 talen, vloeiend wisselen tussen speaker/headset en gesynchroniseerde dempstatus.",
        },
        {
          title: "Stiltedetectie voor spraakberichten",
          description:
            "Detecteert stille opnames lokaal en geeft duidelijke feedback als er geen spraak is opgenomen.",
        },
      ],
    },
    pl: {
      summary:
        "Wyraźniejsze rozmowy głosowe z redukcją szumów, inteligentniejsze wykrywanie pauz i detekcja ciszy w wiadomościach głosowych.",
      highlights: [
        {
          title: "Redukcja szumów klasy studyjnej",
          description:
            "Filtrowanie hałasu w tle i sprzętowa eliminacja echa sprawiają, że Twój głos pozostaje czysty w głośnych miejscach.",
        },
        {
          title: "Lepsze wykrywanie tur i routingu audio",
          description:
            "Bardziej naturalne pauzy we wszystkich 20 językach, płynne przełączanie głośnika/słuchawek i zsynchronizowane wyciszenie.",
        },
        {
          title: "Wykrywanie ciszy w wiadomościach głosowych",
          description:
            "Lokalnie wykrywa ciche nagrania i jasno informuje, gdy nie zarejestrowano mowy.",
        },
      ],
    },
    zh: {
      summary:
        "支持降噪的更清晰语音通话、更智能的轮次检测，以及语音消息静音检测。",
      highlights: [
        {
          title: "录音棚级降噪",
          description:
            "背景噪声过滤与硬件回声消除让你在嘈杂环境中也能保持人声清晰。",
        },
        {
          title: "更智能的轮次检测与音频路由",
          description:
            "20 种语言的停顿识别更自然，扬声器与耳机切换更顺畅，静音状态实时同步。",
        },
        {
          title: "语音消息静音检测",
          description:
            "在本地检测无声录音，未录到语音时给予清晰提示。",
        },
      ],
    },
    hi: {
      summary:
        "नॉइज़ कैंसलेशन के साथ स्पष्ट वॉइस कॉल, स्मार्ट टर्न डिटेक्शन, और वॉइस नोट साइलेंस डिटेक्शन।",
      highlights: [
        {
          title: "स्टूडियो-ग्रेड नॉइज़ कैंसलेशन",
          description:
            "बैकग्राउंड शोर फ़िल्टरिंग और हार्डवेयर इको कैंसलेशन भीड़भाड़ वाली जगहों में भी आपकी आवाज़ स्पष्ट रखते हैं।",
        },
        {
          title: "स्मार्ट टर्न डिटेक्शन और ऑडियो रूटिंग",
          description:
            "सभी 20 भाषाओं में अधिक स्वाभाविक विराम, स्पीकर/हेडसेट स्विचिंग और सिंक की गई म्यूट स्थिति।",
        },
        {
          title: "वॉइस नोट साइलेंस डिटेक्शन",
          description:
            "शांत रिकॉर्डिंग को लोकल स्तर पर पहचानता है और आवाज़ न मिलने पर स्पष्ट फ़ीडबैक देता है।",
        },
      ],
    },
    ar: {
      summary:
        "مكالمات صوتية أوضح مع عزل الضوضاء، واكتشاف أذكى لتبادل الحديث، وكشف الصمت في الرسائل الصوتية.",
      highlights: [
        {
          title: "عزل ضوضاء بجودة الاستوديو",
          description:
            "تصفية الضوضاء الخلفية وإلغاء الصدى عبر العتاد يحافظان على نقاء صوتك في الأماكن المزدحمة.",
        },
        {
          title: "اكتشاف أذكى للتوقف وتوجيه الصوت",
          description:
            "توقفات أكثر طبيعية في جميع اللغات الـ 20، وتبديل سلس بين السماعة ومكبر الصوت، وحالة كتم متزامنة.",
        },
        {
          title: "كشف الصمت في الرسائل الصوتية",
          description:
            "يكتشف التسجيلات الصامتة محليًا ويمنحك تنبيهًا واضحًا عند عدم التقاط أي صوت.",
        },
      ],
    },
    ru: {
      summary:
        "Более чистые голосовые звонки с шумоподавлением, умное определение пауз и распознавание тишины в голосовых сообщениях.",
      highlights: [
        {
          title: "Шумоподавление студийного уровня",
          description:
            "Фильтрация фонового шума и аппаратное эхоподавление сохраняют чёткость голоса в шумных местах.",
        },
        {
          title: "Умные паузы и маршрутизация звука",
          description:
            "Более естественные паузы на всех 20 языках, плавное переключение динамика и гарнитуры и синхронизация отключения микрофона.",
        },
        {
          title: "Обнаружение тишины в голосовых",
          description:
            "Локально определяет пустые записи и ясно сообщает, если речь не была записана.",
        },
      ],
    },
    id: {
      summary:
        "Panggilan suara lebih jernih dengan peredam bising, deteksi giliran bicara lebih cerdas, dan deteksi senyap pada pesan suara.",
      highlights: [
        {
          title: "Peredam bising kelas studio",
          description:
            "Filter kebisingan latar dan peredam gema perangkat keras menjaga suaramu tetap jernih di tempat ramai.",
        },
        {
          title: "Deteksi giliran & perutean audio lebih cerdas",
          description:
            "Jeda lebih alami di semua 20 bahasa, perpindahan speaker/headset lebih mulus, dan status bisu tersinkronisasi.",
        },
        {
          title: "Deteksi senyap pada pesan suara",
          description:
            "Mendeteksi rekaman hening secara lokal dan memberi tahu dengan jelas saat tidak ada suara yang terekam.",
        },
      ],
    },
    ja: {
      summary:
        "ノイズキャンセリングによるクリアな音声通話、より自然な発話検出、ボイスノートの無音検出に対応しました。",
      highlights: [
        {
          title: "スタジオ品質のノイズキャンセリング",
          description:
            "周囲の雑音除去とハードウェアエコーキャンセルで、騒がしい場所でもクリアな音声を保ちます。",
        },
        {
          title: "より賢いターン検出とオーディオ切り替え",
          description:
            "20言語すべてで自然な間合いを実現し、スピーカー/ヘッドセット切り替えやミュート同期も滑らかになりました。",
        },
        {
          title: "ボイスノートの無音検出",
          description:
            "無音の録音を端末上で検知し、音声が入っていない場合は分かりやすく通知します。",
        },
      ],
    },
    ko: {
      summary:
        "노이즈 캔슬링으로 더 또렷해진 음성 통화, 스마트한 발화 전환 감지, 음성 메시지 무음 감지 기능을 제공합니다.",
      highlights: [
        {
          title: "스튜디오급 노이즈 캔슬링",
          description:
            "배경 소음 필터링과 하드웨어 에코 제거로 시끄러운 공간에서도 목소리를 선명하게 유지합니다.",
        },
        {
          title: "스마트한 발화 감지 및 오디오 라우팅",
          description:
            "20개 언어 모두에서 더 자연스러운 멈춤, 부드러운 스피커/헤드셋 전환, 동기화된 음소거 상태를 지원합니다.",
        },
        {
          title: "음성 메시지 무음 감지",
          description:
            "무음 녹음을 기기에서 감지하여 음성이 녹음되지 않았을 때 명확히 알려줍니다.",
        },
      ],
    },
    tr: {
      summary:
        "Gürültü engellemeyle daha net sesli aramalar, daha akıllı konuşma sırası algılama ve sesli notlarda sessizlik algılama.",
      highlights: [
        {
          title: "Stüdyo kalitesinde gürültü engelleme",
          description:
            "Arka plan gürültü filtreleme ve donanımsal yankı engelleme kalabalık ortamlarda sesini net tutar.",
        },
        {
          title: "Daha akıllı sıra algılama ve ses yönlendirme",
          description:
            "20 dilin tamamında daha doğal duraklamalar, akıcı hoparlör/kulaklık geçişi ve senkronize sessize alma.",
        },
        {
          title: "Sesli not sessizlik algılama",
          description:
            "Sessiz kayıtları yerel olarak algılar ve konuşma yakalanmadığında net geri bildirim verir.",
        },
      ],
    },
    vi: {
      summary:
        "Cuộc gọi thoại rõ nét hơn với khử ồn, nhận diện lượt nói thông minh hơn và phát hiện im lặng cho tin nhắn thoại.",
      highlights: [
        {
          title: "Khử ồn chuẩn phòng thu",
          description:
            "Lọc tạp âm nền và khử vang phần cứng giúp giọng nói của bạn luôn trong trẻo ở nơi ồn ào.",
        },
        {
          title: "Nhận diện lượt nói và định tuyến âm thanh thông minh",
          description:
            "Khoảng nghỉ tự nhiên hơn trên cả 20 ngôn ngữ, chuyển loa/tai nghe mượt mà và đồng bộ trạng thái tắt tiếng.",
        },
        {
          title: "Phát hiện im lặng trong tin nhắn thoại",
          description:
            "Phát hiện bản ghi không có tiếng ngay trên thiết bị và thông báo rõ khi không thu được giọng nói.",
        },
      ],
    },
  },
  "1.0.14": {
    es: {
      summary:
        "Mantener pulsado 500 ms para llamar desde Inicio, los 20 idiomas globales principales y ajustes coherentes del idioma de explicación.",
      highlights: [
        {
          title: "Llamada instantánea manteniendo 500 ms",
          description:
            "Mantén pulsada la esfera de voz en Inicio medio segundo para entrar directamente a una llamada.",
        },
        {
          title: "Los 20 idiomas globales principales",
          description:
            "Elige entre 20 idiomas compatibles con voces dedicadas de ElevenLabs y ajustes de explicación por idioma.",
        },
        {
          title: "Cambio de idioma coherente",
          description:
            "Inicio, Temas, Roleplays y Amigos IA se mantienen alineados al cambiar tu idioma de aprendizaje o explicación.",
        },
      ],
    },
    fr: {
      summary:
        "Appui long de 500 ms pour appeler depuis l’Accueil, top 20 des langues mondiales et paramètres cohérents de langue d’explication.",
      highlights: [
        {
          title: "Appel instantané en maintenant 500 ms",
          description:
            "Maintiens l’orbe vocal de l’Accueil pendant une demi-seconde pour lancer directement un appel.",
        },
        {
          title: "Top 20 des langues mondiales",
          description:
            "Choisis parmi 20 langues avec des voix ElevenLabs dédiées et des réglages d’explication par langue.",
        },
        {
          title: "Changement de langue cohérent",
          description:
            "Accueil, Thèmes, Jeux de rôle et Amis IA restent alignés lorsque tu changes de langue.",
        },
      ],
    },
    de: {
      summary:
        "Schnelleres 500-ms-Gedrückthalten für Anrufe ab Startseite, Top 20 Weltsprachen und konsistente Erklärungssprache-Einstellungen.",
      highlights: [
        {
          title: "Sofortanruf durch 500 ms Gedrückthalten",
          description:
            "Halte den Sprach-Orb auf der Startseite eine halbe Sekunde gedrückt, um direkt einen Anruf zu starten.",
        },
        {
          title: "Top 20 Weltsprachen",
          description:
            "Wähle aus 20 unterstützten Sprachen mit eigenen ElevenLabs-Stimmen und Erklärungssprache pro Sprache.",
        },
        {
          title: "Konsistenter Sprachwechsel",
          description:
            "Startseite, Themen, Rollenspiele und KI-Freunde bleiben beim Wechsel der Ziel- oder Unterrichtssprache sauber synchron.",
        },
      ],
    },
    it: {
      summary:
        "Chiamata rapida tenendo premuto 500 ms dalla Home, top 20 lingue globali e impostazioni coerenti della lingua di spiegazione.",
      highlights: [
        {
          title: "Chiamata istantanea con pressione di 500 ms",
          description:
            "Tieni premuta la sfera vocale in Home per mezzo secondo per entrare subito in chiamata.",
        },
        {
          title: "Top 20 lingue globali",
          description:
            "Scegli tra 20 lingue supportate con voci ElevenLabs dedicate e impostazioni di spiegazione per lingua.",
        },
        {
          title: "Cambio lingua coerente",
          description:
            "Home, Argomenti, Roleplay e Amici IA restano perfettamente allineati quando cambi lingua.",
        },
      ],
    },
    pt: {
      summary:
        "Chamada rápida segurando 500 ms no Início, top 20 idiomas globais e configurações consistentes de idioma de explicação.",
      highlights: [
        {
          title: "Chamada instantânea segurando 500 ms",
          description:
            "Pressione e segure o orbe de voz no Início por meio segundo para entrar direto na chamada.",
        },
        {
          title: "Top 20 idiomas globais",
          description:
            "Escolha entre 20 idiomas com vozes dedicadas da ElevenLabs e idioma de explicação por língua.",
        },
        {
          title: "Troca de idioma consistente",
          description:
            "Início, Temas, Roleplays e Amigos de IA permanecem alinhados quando você muda de idioma.",
        },
      ],
    },
    nl: {
      summary:
        "Sneller 500 ms ingedrukt houden om te bellen vanaf Start, top 20 wereldtalen en consistente uitlegtaal-instellingen.",
      highlights: [
        {
          title: "Direct bellen door 500 ms vast te houden",
          description:
            "Houd de spraakbol op Start een halve seconde ingedrukt om meteen een gesprek te starten.",
        },
        {
          title: "Top 20 wereldtalen",
          description:
            "Kies uit 20 ondersteunde talen met speciale ElevenLabs-stemmen en uitlegtaal per taal.",
        },
        {
          title: "Consistente taalwissel",
          description:
            "Start, Onderwerpen, Rollenspellen en AI-vrienden blijven netjes op één lijn wanneer je van taal wisselt.",
        },
      ],
    },
    pl: {
      summary:
        "Szybsze przytrzymanie 500 ms, aby zadzwonić z ekranu głównego, 20 najpopularniejszych języków świata i spójne ustawienia języka wyjaśnień.",
      highlights: [
        {
          title: "Natychmiastowe połączenie po 500 ms",
          description:
            "Przytrzymaj kulę głosową na ekranie głównym przez pół sekundy, aby od razu rozpocząć rozmowę.",
        },
        {
          title: "Top 20 języków świata",
          description:
            "Wybieraj spośród 20 języków z dedykowanymi głosami ElevenLabs i oddzielnymi ustawieniami wyjaśnień.",
        },
        {
          title: "Spójne przełączanie języków",
          description:
            "Ekran główny, Tematy, Scenki i Znajomi AI pozostają zsynchronizowane po zmianie języka nauki lub wyjaśnień.",
        },
      ],
    },
    zh: {
      summary:
        "首页长按 500 毫秒极速发起通话、支持全球前 20 大语言，以及一致的讲解语言设置。",
      highlights: [
        {
          title: "500 毫秒长按即刻通话",
          description:
            "在首页长按语音球半秒即可直接进入实时语音通话。",
        },
        {
          title: "全球前 20 大语言",
          description:
            "支持 20 种热门语言，配备专属 ElevenLabs 语音和按语言独立的讲解语言设置。",
        },
        {
          title: "一致的语言切换体验",
          description:
            "切换目标语言或教学语言时，首页、主题、角色扮演和 AI 好友都会保持同步。",
        },
      ],
    },
    hi: {
      summary:
        "होम से तेज़ 500ms होल्ड-टू-कॉल, शीर्ष 20 वैश्विक भाषाएँ, और सुसंगत व्याख्या भाषा सेटिंग्स।",
      highlights: [
        {
          title: "तुरंत 500ms होल्ड-टू-कॉल",
          description:
            "सीधे कॉल शुरू करने के लिए होम वॉइस ऑर्ब को आधे सेकंड तक दबाकर रखें।",
        },
        {
          title: "शीर्ष 20 वैश्विक भाषाएँ",
          description:
            "समर्पित ElevenLabs आवाज़ों और प्रति-भाषा व्याख्या सेटिंग्स के साथ 20 समर्थित भाषाओं में से चुनें।",
        },
        {
          title: "सुसंगत भाषा स्विचिंग",
          description:
            "लक्ष्य या शिक्षण भाषा बदलने पर होम, विषय, रोलप्ले और AI मित्र एक साथ अपडेट रहते हैं।",
        },
      ],
    },
    ar: {
      summary:
        "اتصال أسرع بالضغط المطوّل 500 مللي ثانية من الرئيسية، وأهم 20 لغة عالمية، وإعدادات متسقة للغة الشرح.",
      highlights: [
        {
          title: "اتصال فوري بالضغط لمدة 500 مللي ثانية",
          description:
            "اضغط مطولًا على كرة الصوت في الشاشة الرئيسية لنصف ثانية للدخول مباشرة في مكالمة.",
        },
        {
          title: "أهم 20 لغة عالمية",
          description:
            "اختر من بين 20 لغة مدعومة بأصوات ElevenLabs مخصصة وإعدادات شرح لكل لغة.",
        },
        {
          title: "تبديل لغة متسق",
          description:
            "تبقى الرئيسية والموضوعات والمحاكاة وأصدقاء الذكاء الاصطناعي متناغمة عند تغيير لغة التعلم أو الشرح.",
        },
      ],
    },
    ru: {
      summary:
        "Быстрый звонок удержанием 500 мс с главного экрана, топ-20 мировых языков и согласованные настройки языка объяснений.",
      highlights: [
        {
          title: "Мгновенный звонок за 500 мс",
          description:
            "Удерживайте голосовую сферу на главном экране полсекунды, чтобы сразу начать звонок.",
        },
        {
          title: "Топ-20 мировых языков",
          description:
            "Выбирайте из 20 поддерживаемых языков с выделенными голосами ElevenLabs и индивидуальным языком объяснений.",
        },
        {
          title: "Согласованное переключение языков",
          description:
            "Главная, Темы, Ролевые игры и ИИ-друзья остаются синхронизированными при смене языка.",
        },
      ],
    },
    id: {
      summary:
        "Tahan 500 md lebih cepat untuk menelepon dari Beranda, 20 bahasa global teratas, dan pengaturan bahasa penjelasan yang konsisten.",
      highlights: [
        {
          title: "Tahan 500 md untuk langsung menelepon",
          description:
            "Tekan dan tahan bola suara di Beranda selama setengah detik untuk langsung masuk ke panggilan.",
        },
        {
          title: "20 bahasa global teratas",
          description:
            "Pilih dari 20 bahasa yang didukung dengan suara ElevenLabs khusus dan pengaturan bahasa penjelasan per bahasa.",
        },
        {
          title: "Pergantian bahasa yang konsisten",
          description:
            "Beranda, Topik, Roleplay, dan Teman AI tetap selaras saat kamu mengganti bahasa target atau bahasa pengantar.",
        },
      ],
    },
    ja: {
      summary:
        "ホームから500ms長押しですぐ通話、世界の主要20言語対応、解説言語設定の一貫性を向上しました。",
      highlights: [
        {
          title: "500ms長押しで即通話",
          description:
            "ホームの音声オーブを0.5秒長押しするだけで、すぐに通話へ入れます。",
        },
        {
          title: "世界の主要20言語に対応",
          description:
            "専用のElevenLabs音声と言語ごとの解説設定を備えた20言語から選べます。",
        },
        {
          title: "一貫した言語切り替え",
          description:
            "学習言語や解説言語を切り替えても、ホーム・トピック・ロールプレイ・AIフレンドが連動します。",
        },
      ],
    },
    ko: {
      summary:
        "홈에서 500ms 길게 눌러 바로 통화, 글로벌 주요 20개 언어 지원, 일관된 설명 언어 설정을 제공합니다.",
      highlights: [
        {
          title: "500ms 길게 눌러 즉시 통화",
          description:
            "홈 화면의 음성 오브를 0.5초간 길게 누르면 바로 통화를 시작할 수 있습니다.",
        },
        {
          title: "글로벌 주요 20개 언어",
          description:
            "전용 ElevenLabs 음성과 언어별 설명 설정을 갖춘 20개 지원 언어 중에서 선택하세요.",
        },
        {
          title: "일관된 언어 전환",
          description:
            "학습 언어 또는 설명 언어를 변경해도 홈, 주제, 롤플레이, AI 친구가 깔끔하게 동기화됩니다.",
        },
      ],
    },
    tr: {
      summary:
        "Ana ekrandan 500 ms basılı tutarak hızlı arama, en popüler 20 küresel dil ve tutarlı açıklama dili ayarları.",
      highlights: [
        {
          title: "500 ms basılı tutarak anında arama",
          description:
            "Doğrudan aramaya geçmek için Ana sayfadaki ses küresine yarım saniye basılı tut.",
        },
        {
          title: "En popüler 20 küresel dil",
          description:
            "Özel ElevenLabs sesleri ve dil bazlı açıklama ayarlarıyla 20 desteklenen dil arasından seçim yap.",
        },
        {
          title: "Tutarlı dil değiştirme",
          description:
            "Hedef veya anlatım dilini değiştirdiğinde Ana sayfa, Konular, Rol Yapma ve Yapay Zeka Arkadaşları uyumlu kalır.",
        },
      ],
    },
    vi: {
      summary:
        "Nhấn giữ 500ms gọi nhanh từ Trang chủ, 20 ngôn ngữ phổ biến nhất thế giới và cài đặt ngôn ngữ giải thích đồng bộ.",
      highlights: [
        {
          title: "Nhấn giữ 500ms để gọi ngay",
          description:
            "Nhấn giữ quả cầu giọng nói trên Trang chủ nửa giây để vào cuộc gọi ngay lập tức.",
        },
        {
          title: "Top 20 ngôn ngữ toàn cầu",
          description:
            "Chọn từ 20 ngôn ngữ được hỗ trợ với giọng nói ElevenLabs chuyên biệt và cài đặt giải thích riêng cho từng ngôn ngữ.",
        },
        {
          title: "Chuyển đổi ngôn ngữ nhất quán",
          description:
            "Trang chủ, Chủ đề, Nhập vai và Bạn AI luôn đồng bộ khi bạn đổi ngôn ngữ học hoặc ngôn ngữ giải thích.",
        },
      ],
    },
  },
  "1.0.13": {
    es: {
      summary:
        "Chat 1:1 entre estudiantes con notas de voz, archivos adjuntos, presencia en vivo y diseño V2 renovado.",
      highlights: [
        {
          title: "Chat entre compañeros y notas de voz",
          description:
            "Practica directamente con otros estudiantes mediante texto, notas de voz, adjuntos y traducciones al instante.",
        },
        {
          title: "Presencia en vivo y acabado visual V2",
          description:
            "Indicadores de conexión en tiempo real, nuevos tokens de color y tipografía Lexend nítida.",
        },
      ],
    },
    fr: {
      summary:
        "Chat 1:1 entre apprenants avec messages vocaux, pièces jointes, présence en direct et visuels V2 modernisés.",
      highlights: [
        {
          title: "Chat entre pairs et messages vocaux",
          description:
            "Pratique directement avec d’autres apprenants par texte, messages vocaux, pièces jointes et traductions instantanées.",
        },
        {
          title: "Présence en direct et finition visuelle V2",
          description:
            "Indicateurs de statut en ligne en temps réel, palette de couleurs revue et typographie Lexend nette.",
        },
      ],
    },
    de: {
      summary:
        "1:1-Peer-Chat mit Sprachnachrichten, Anhängen, Live-Präsenz und überarbeitetem V2-Design.",
      highlights: [
        {
          title: "Peer-Chat & Sprachnachrichten",
          description:
            "Übe direkt mit anderen Lernenden per Text, Sprachnachrichten, Anhängen und Sofortübersetzungen.",
        },
        {
          title: "Live-Präsenz & V2-Feinschliff",
          description:
            "Online-Statusanzeigen in Echtzeit, aktualisierte Farb-Tokens und klare Lexend-Typografie.",
        },
      ],
    },
    it: {
      summary:
        "Chat 1:1 tra studenti con note vocali, allegati, presenza dal vivo e grafica V2 rinnovata.",
      highlights: [
        {
          title: "Chat tra pari e note vocali",
          description:
            "Esercitati direttamente con altri studenti tramite testo, note vocali, allegati e traduzioni istantanee.",
        },
        {
          title: "Presenza dal vivo e rifinitura V2",
          description:
            "Indicatori online in tempo reale, nuovi token colore e tipografia Lexend nitida.",
        },
      ],
    },
    pt: {
      summary:
        "Chat 1:1 entre estudantes com notas de voz, anexos, presença ao vivo e visual V2 renovado.",
      highlights: [
        {
          title: "Chat entre colegas e notas de voz",
          description:
            "Pratique diretamente com outros estudantes usando texto, notas de voz, anexos e traduções instantâneas.",
        },
        {
          title: "Presença ao vivo e polimento visual V2",
          description:
            "Indicadores de status online em tempo real, paleta de cores atualizada e tipografia Lexend nítida.",
        },
      ],
    },
    nl: {
      summary:
        "1:1 peer-chat met spraakberichten, bijlagen, live aanwezigheid en vernieuwde V2-vormgeving.",
      highlights: [
        {
          title: "Peer-chat & spraakberichten",
          description:
            "Oefen direct met andere leerlingen via tekst, spraakberichten, bijlagen en directe vertalingen.",
        },
        {
          title: "Live aanwezigheid & V2-afwerking",
          description:
            "Realtime onlinestatus, vernieuwde kleurtokens en strakke Lexend-typografie.",
        },
      ],
    },
    pl: {
      summary:
        "Czat 1:1 z innymi uczniami z wiadomościami głosowymi, załącznikami, statusem online na żywo i odświeżonym wyglądem V2.",
      highlights: [
        {
          title: "Czat z innymi i wiadomości głosowe",
          description:
            "Ćwicz bezpośrednio z innymi uczniami za pomocą tekstu, wiadomości głosowych, załączników i natychmiastowych tłumaczeń.",
        },
        {
          title: "Status online na żywo i wygląd V2",
          description:
            "Wskaźniki obecności w czasie rzeczywistym, odświeżone kolory i czytelna typografia Lexend.",
        },
      ],
    },
    zh: {
      summary:
        "1 对 1 语伴聊天支持语音消息、附件、实时在线状态，以及焕然一新的 V2 视觉设计。",
      highlights: [
        {
          title: "语伴聊天与语音消息",
          description:
            "通过文字、语音消息、附件和即时翻译直接与其他学习者一起练习。",
        },
        {
          title: "实时在线状态与 V2 视觉升级",
          description:
            "实时在线指示器、全新配色以及清晰的 Lexend 字体排版。",
        },
      ],
    },
    hi: {
      summary:
        "वॉइस नोट्स, अटैचमेंट, लाइव उपस्थिति और नए V2 विज़ुअल्स के साथ 1:1 पीयर चैट।",
      highlights: [
        {
          title: "पीयर चैट और वॉइस नोट्स",
          description:
            "टेक्स्ट, वॉइस नोट्स, अटैचमेंट और तुरंत अनुवाद के साथ अन्य शिक्षार्थियों से सीधे अभ्यास करें।",
        },
        {
          title: "लाइव उपस्थिति और V2 विज़ुअल पॉलिश",
          description:
            "रीयल-टाइम ऑनलाइन स्थिति संकेतक, अपडेटेड रंग टोकन और स्पष्ट Lexend टाइपोग्राफ़ी।",
        },
      ],
    },
    ar: {
      summary:
        "محادثة فردية 1:1 مع رسائل صوتية ومرفقات وحالة اتصال مباشرة وتصميم V2 محدّث.",
      highlights: [
        {
          title: "محادثة الأقران والرسائل الصوتية",
          description:
            "تدرّب مباشرة مع متعلمين آخرين عبر النصوص والرسائل الصوتية والمرفقات والترجمة الفورية.",
        },
        {
          title: "الحالة المباشرة وتحسينات V2 البصرية",
          description:
            "مؤشرات اتصال فورية وألوان محدثة وخط Lexend واضح وأنيق.",
        },
      ],
    },
    ru: {
      summary:
        "Чат 1 на 1 с голосовыми сообщениями, вложениями, статусом онлайн в реальном времени и обновлённым дизайном V2.",
      highlights: [
        {
          title: "Чат с собеседниками и голосовые",
          description:
            "Практикуйтесь напрямую с другими учениками через текст, голосовые сообщения, вложения и мгновенный перевод.",
        },
        {
          title: "Живой статус и визуальное обновление V2",
          description:
            "Индикаторы онлайн в реальном времени, обновлённая палитра и чёткая типографика Lexend.",
        },
      ],
    },
    id: {
      summary:
        "Obrolan 1:1 sesama pelajar dengan pesan suara, lampiran, status online langsung, dan tampilan V2 yang diperbarui.",
      highlights: [
        {
          title: "Obrolan sesama pelajar & pesan suara",
          description:
            "Berlatih langsung bersama pelajar lain lewat teks, pesan suara, lampiran, dan terjemahan instan.",
        },
        {
          title: "Status online langsung & pemolesan V2",
          description:
            "Indikator status online real-time, token warna terbaru, dan tipografi Lexend yang tajam.",
        },
      ],
    },
    ja: {
      summary:
        "ボイスノート・添付ファイル・リアルタイム在席表示を備えた1対1の学習者チャットと刷新されたV2ビジュアル。",
      highlights: [
        {
          title: "学習者チャット＆ボイスノート",
          description:
            "テキスト、ボイスノート、添付ファイル、即時翻訳を使って他の学習者と直接練習できます。",
        },
        {
          title: "ライブ在席表示＆V2デザイン刷新",
          description:
            "リアルタイムのオンライン表示、刷新されたカラートークン、見やすいLexendタイポグラフィを採用。",
        },
      ],
    },
    ko: {
      summary:
        "음성 메시지, 첨부 파일, 실시간 접속 상태 표시가 포함된 1:1 학습자 채팅과 새롭게 단장한 V2 비주얼.",
      highlights: [
        {
          title: "1:1 채팅 및 음성 메시지",
          description:
            "텍스트, 음성 메시지, 첨부 파일, 즉시 번역으로 다른 학습자와 직접 연습해 보세요.",
        },
        {
          title: "실시간 접속 상태 및 V2 비주얼 개선",
          description:
            "실시간 온라인 표시, 업데이트된 컬러 토큰, 선명한 Lexend 타이포그래피를 적용했습니다.",
        },
      ],
    },
    tr: {
      summary:
        "Sesli notlar, ekler, canlı çevrimiçi durumu ve yenilenen V2 görünümüyle 1:1 öğrenci sohbeti.",
      highlights: [
        {
          title: "Eşli sohbet ve sesli notlar",
          description:
            "Metin, sesli not, ekler ve anlık çevirilerle diğer öğrencilerle doğrudan pratik yap.",
        },
        {
          title: "Canlı çevrimiçi durumu ve V2 görünümü",
          description:
            "Gerçek zamanlı çevrimiçi göstergeleri, güncellenmiş renk tonları ve net Lexend tipografisi.",
        },
      ],
    },
    vi: {
      summary:
        "Trò chuyện 1:1 giữa người học với tin nhắn thoại, tệp đính kèm, trạng thái trực tuyến và giao diện V2 mới.",
      highlights: [
        {
          title: "Trò chuyện 1:1 & tin nhắn thoại",
          description:
            "Luyện tập trực tiếp với người học khác qua tin nhắn, tin nhắn thoại, tệp đính kèm và dịch tức thì.",
        },
        {
          title: "Trạng thái trực tuyến & diện mạo V2",
          description:
            "Hiển thị trực tuyến theo thời gian thực, bảng màu mới và kiểu chữ Lexend sắc nét.",
        },
      ],
    },
  },
};
