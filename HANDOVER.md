# HANDOVER — HUMAYRA (নতুন চ্যাটে প্রথমে এটা পড়ো)

## কীভাবে রিজিউম করবে

১. এই ফাইল পুরোটা পড়ো। তারপর DECISIONS.md, REQUIREMENTS.md।
২. bash ~/HUMAYRA-/check.sh চালাও — ALL GREEN না হলে আগে সেটা ঠিক করো, নতুন কাজ নয়।
৩. HANDOVER-এর "পরের ধাপ" অংশের প্রথম অসম্পূর্ণ ব্লক ধরো। একবারে এক ব্লক।
৪. প্রতিটা ব্লকের পর check.sh, তারপর কমিট, তারপর বিল্ড।

## অবস্থা

শাখা: m3-wip। main স্থির।
শেষ সবুজ কমিট: 73a1263 (DeviceTools পুনর্লিখন)।
ট্যাগ: green-fastpath, green-b4, good-core-1226-2011।
এই চ্যাটে অসম্পূর্ণ: BengaliNum.kt যোগ হয়েছে, বিল্ড হয়নি।

## হয়ে গেছে

- core/Risk, Redactor, AuditLog (হ্যাশ-চেইন), Governor, Latency
- core/DeviceTools (টর্চ, ভলিউম, ব্রাইটেন্স, ব্যাটারি, স্টোরেজ, অ্যাপ খোলা ও সার্চ)
- core/FastPath (বাংলা অঙ্ক, on/off স্মৃতি), core/BengaliRomanizer (নিয়ম-ভিত্তিক)
- core/BengaliNum (০–৯৯ সম্পূর্ণ, শতক/হাজার), core/MediaTools (Pollinations ছবি)
- core/ToolBus, ToolRegistry, check.sh, REQUIREMENTS.md, DECISIONS.md

## চলছে (এই চ্যাটে শেষ কাজ)
- কীস্টোর তৈরি হয়েছে: humayra-release.jks, alias humayra, store pass HumayraGod2026!Ks, key pass HumayraGod2026!Key।
- বাকি: GitHub-এ ৪টা Secret (KEYSTORE_B64, KEYSTORE_PASS, KEY_ALIAS, KEY_PASS), তারপর build.gradle.kts-এ signingConfigs আর build.yml-এ ডিকোড ধাপ।
- এটা শেষ না হলে প্রতিটা APK-তে আনইনস্টল লাগবে।

## পরের ধাপ, এই ক্রমে

E1 ShellRunner.kt — sh -c, ২০ সেকেন্ড টাইমআউট, আউটপুট ক্যাপ
E2 ShellGate.kt — ঝুঁকি ঠিক করা, পড়া L0, বদল L2
E3 Shizuku পথ + tsu পথ, দুটোই না থাকলে সৎ ব্যর্থতা
H1 ScopeGate.kt + scope.txt
H2 প্যাসিভ রিকন: whois, dig, subfinder, curl -I
H3 nmap র‍্যাপার (রুটে SYN, নাহলে connect)
H4 রিপোর্ট টেমপ্লেট
N1 Venice key ভল্ট + ভিডিও টুল (আনসেন্সরড)
N2 লোকাল মডেল অফলাইন
N3 টাইমলাইন/HUD

## নিয়ম (না মানলে ভাঙবে)
- একবারে এক ব্লক পেস্ট। Termux লম্বা পেস্ট কেটে ফেলে।
- নতুন লাইন হারায়, তাই printf + tr দিয়ে লিখি। কোডে ~ থাকলে ডেলিমিটার বদলাও।
- heredoc (cat << END) এই ফোনে কাজ করে না।
- প্রতিটা ব্লকের পর check.sh, তারপর কমিট, তারপর বিল্ড।
- MainActivity-তে কিছু যোগ করো না, UI Compose (PortraitMainScreen) আর সেশন (HumayraSession) এ।
- protected: AndroidManifest.xml, build.gradle.kts, policy, server bootstrap, keystore।

## না-ছোঁয়া
- humayra-release.jks কখনো মুছবে না। হারালে আর আপডেট দেওয়া যাবে না।
- রিপো পাবলিক, তাই কীস্টোর কমিট করো না, শুধু Secret-এ।
- FaceBook/ম্যাপ alias তালিকা বাড়াও, কিন্তু রোমানাইজারই প্রধান পথ।

## সীমা (ভুয়া প্রতিশ্রুতি নয়)
- ASR নাম-বিশেষণে ভুল করবে।
- খালি অ্যাক্সেসিবিলিটি ট্রি (গেম, WebView) — ওখানে কোঅর্ডিনেট/ভিশন লাগে।
- Wi-Fi মনিটর মোড ফোনের চিপে হয় না।
- GPU hashcat, Docker ফোনে নেই।
- Play Integrity-নির্ভর অ্যাপ মড করা কষ্টকর।

## ২ জানুয়ারি — সেশন সমাপ্তির আগে
- শেষ সবুজ: 8639922
- যাচাইহীন: Input.kt, Bridge.kt, type/sh টুল, app_index, LocalBrain
- RESUME.md লেখা হয়েছে — নতুন চ্যাট ওখান থেকেই শুরু
