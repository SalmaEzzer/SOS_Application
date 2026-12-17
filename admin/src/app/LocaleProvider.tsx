import { createContext, useContext, useMemo, useState, type PropsWithChildren } from "react";

export type Locale = "fr-MA" | "ar-MA";
type MessageKey = keyof typeof messages["fr-MA"];
interface LocaleContextValue {
  locale: Locale;
  direction: "ltr" | "rtl";
  setLocale: (locale: Locale) => void;
  t: (key: MessageKey) => string;
}

const messages = {
  "fr-MA": {
    brand: "SOS",
    admin: "Administration",
    menu: "Menu principal",
    dashboard: "Vue d’ensemble",
    resources: "Ressources",
    categories: "Catégories",
    cities: "Villes",
    users: "Utilisateurs",
    proposals: "Propositions",
    reports: "Signalements",
    emergency: "Contacts d’urgence",
    settings: "Paramètres",
    logout: "Déconnexion",
    language: "Langue de l’interface",
    french: "Français",
    arabic: "العربية",
    loginTitle: "Connexion administrateur",
    loginSubtitle: "Connectez-vous avec un compte autorisé par SOS.",
    email: "Adresse e-mail",
    password: "Mot de passe",
    login: "Se connecter",
    loginBusy: "Vérification…",
    loginSecure: "Accès réservé aux comptes administrateur actifs.",
    loginForbidden: "Ce compte ne possède pas le rôle ADMIN.",
    loginUnauthorized: "Adresse e-mail ou mot de passe invalide.",
    loginNetwork: "Le backend est injoignable. Vérifiez la connexion et réessayez.",
    loginServer: "Le service rencontre un problème. Réessayez plus tard.",
    loginUnknown: "La connexion n’a pas abouti. Réessayez.",
    loginRequest: "Vérifiez les informations saisies.",
    welcome: "Bienvenue dans l’administration SOS",
    welcomeText: "Les outils de gestion apparaîtront ici au fil des modules. Le tableau de bord n’affiche aucune statistique avant que l’API correspondante soit disponible.",
    backendVerified: "Accès ADMIN confirmé par le backend",
    modules: "Modules d’administration",
    moduleReady: "Squelette prêt · API métier à développer",
    moduleTitle: "Module préparatoire",
    moduleText: "Cette page est une structure de navigation. Les données et actions seront ajoutées par le responsable du module quand les endpoints backend seront disponibles.",
    noData: "Aucune donnée n’est chargée dans cette fondation.",
    noDataHelp: "Cette page ne présente ni exemples fictifs ni opérations simulées.",
    connectionLost: "La session a expiré ou n’est plus autorisée. Connectez-vous à nouveau.",
    forbidden: "Le backend a refusé cet accès administrateur.",
    error: "Une erreur est survenue.",
    loading: "Chargement…",
    pageMissing: "Cette page n’existe pas.",
    backHome: "Retour au tableau de bord",
    loginRequired: "Veuillez vous connecter pour continuer.",
    settingsText: "Les préférences et paramètres d’administration seront ajoutés après validation des besoins.",
  },
  "ar-MA": {
    brand: "SOS",
    admin: "الإدارة",
    menu: "القائمة الرئيسية",
    dashboard: "نظرة عامة",
    resources: "الموارد",
    categories: "الفئات",
    cities: "المدن",
    users: "المستخدمون",
    proposals: "الاقتراحات",
    reports: "البلاغات",
    emergency: "جهات الاتصال للطوارئ",
    settings: "الإعدادات",
    logout: "تسجيل الخروج",
    language: "لغة الواجهة",
    french: "Français",
    arabic: "العربية",
    loginTitle: "دخول المسؤول",
    loginSubtitle: "سجّل الدخول بحساب مخوّل من SOS.",
    email: "البريد الإلكتروني",
    password: "كلمة المرور",
    login: "تسجيل الدخول",
    loginBusy: "جارٍ التحقق…",
    loginSecure: "الدخول مخصص لحسابات المسؤول النشطة.",
    loginForbidden: "هذا الحساب لا يملك صلاحية ADMIN.",
    loginUnauthorized: "البريد الإلكتروني أو كلمة المرور غير صحيحة.",
    loginNetwork: "تعذر الاتصال بالخادم. تحقق من الاتصال وحاول مجدداً.",
    loginServer: "الخدمة تواجه مشكلة. حاول لاحقاً.",
    loginUnknown: "تعذر تسجيل الدخول. حاول مجدداً.",
    loginRequest: "تحقق من المعلومات المدخلة.",
    welcome: "مرحباً بك في إدارة SOS",
    welcomeText: "ستظهر أدوات الإدارة هنا عند تجهيز الوحدات. لا يعرض هذا القسم إحصاءات قبل توفر واجهة API.",
    backendVerified: "تم تأكيد صلاحية ADMIN من الخادم",
    modules: "وحدات الإدارة",
    moduleReady: "الهيكل جاهز · واجهة API قيد التطوير",
    moduleTitle: "وحدة قيد الإعداد",
    moduleText: "هذه الصفحة هي هيكل للتنقل. ستضاف البيانات والإجراءات من مسؤول الوحدة عند توفر واجهات الخادم.",
    noData: "لا توجد بيانات محمّلة في هذه المرحلة التأسيسية.",
    noDataHelp: "لا تعرض هذه الصفحة بيانات تجريبية أو عمليات وهمية.",
    connectionLost: "انتهت الجلسة أو لم تعد مخوّلة. سجّل الدخول مجدداً.",
    forbidden: "رفض الخادم هذا الوصول الإداري.",
    error: "حدث خطأ.",
    loading: "جارٍ التحميل…",
    pageMissing: "هذه الصفحة غير موجودة.",
    backHome: "العودة إلى لوحة التحكم",
    loginRequired: "يرجى تسجيل الدخول للمتابعة.",
    settingsText: "ستضاف تفضيلات وإعدادات الإدارة بعد اعتماد الاحتياجات.",
  },
} as const;

const LocaleContext = createContext<LocaleContextValue | null>(null);

export function LocaleProvider({ children }: PropsWithChildren) {
  const [locale, setLocale] = useState<Locale>("fr-MA");
  const value = useMemo<LocaleContextValue>(() => ({
    locale,
    direction: locale === "ar-MA" ? "rtl" : "ltr",
    setLocale,
    t: (key) => messages[locale][key] ?? messages["fr-MA"][key],
  }), [locale]);
  return <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>;
}

export function useLocale(): LocaleContextValue {
  const context = useContext(LocaleContext);
  if (!context) throw new Error("useLocale doit être utilisé dans LocaleProvider.");
  return context;
}
