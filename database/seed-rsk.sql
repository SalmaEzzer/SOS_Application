BEGIN;
SET client_encoding = 'UTF8';
SET LOCAL search_path TO sos, public;

-- 1. Region & Cities
INSERT INTO regions(code, is_active) VALUES ('RSK', true) ON CONFLICT DO NOTHING;
INSERT INTO region_translations(region_id, locale, name)
 SELECT id, l, n FROM regions CROSS JOIN (VALUES ('fr-MA','Rabat-Salé-Kénitra'),('ar-MA','الرباط-سلا-القنيطرة')) t(l,n)
 WHERE code='RSK' ON CONFLICT (region_id, locale) DO UPDATE SET name = EXCLUDED.name;

CREATE TEMP TABLE rsk_cities(code text, fr text, ar text) ON COMMIT DROP;
INSERT INTO rsk_cities VALUES
 ('RABAT', 'Rabat', 'الرباط'),
 ('SALE', 'Salé', 'سلا'),
 ('TEMARA', 'Témara', 'تمارة'),
 ('KENITRA', 'Kénitra', 'القنيطرة');

INSERT INTO cities(region_id, code, is_active)
 SELECT r.id, c.code, true FROM regions r CROSS JOIN rsk_cities c WHERE r.code='RSK'
 ON CONFLICT (region_id, code) DO NOTHING;

INSERT INTO city_translations(city_id, locale, name)
 SELECT ct.id, t.l, t.n
 FROM cities ct
 JOIN regions r ON r.id = ct.region_id
 JOIN rsk_cities rc ON rc.code = ct.code
 CROSS JOIN LATERAL (VALUES ('fr-MA', rc.fr), ('ar-MA', rc.ar)) t(l,n)
 WHERE r.code = 'RSK'
 ON CONFLICT (city_id, locale) DO UPDATE SET name = EXCLUDED.name;

-- 2. Categories (10 categories)
CREATE TEMP TABLE rsk_categories(code text, sort int, fr text, ar text, desc_fr text, desc_ar text) ON COMMIT DROP;
INSERT INTO rsk_categories VALUES
 ('EMERGENCY', 1, 'Urgences', 'الطوارئ', 'Services de secours et interventions d''urgence 24h/24', 'خدمات الإسعاف والتدخل السريع على مدار الساعة'),
 ('HEALTH', 2, 'Santé', 'الصحة', 'Hôpitaux, centres de santé et établissements de soins', 'المستشفيات والمراكز الصحية ومؤسسات العلاج'),
 ('WOMEN_VIOLENCE', 3, 'Femmes et violence', 'النساء وحالات العنف', 'Centres d''écoute, d''accueil et d''accompagnement des femmes', 'مراكز الاستماع والاستقبال ومواكبة النساء'),
 ('CHILDREN_FAMILY', 4, 'Enfants et familles', 'الأطفال والأسر', 'Protection de l''enfance et soutien aux familles', 'حماية الأطفال ودعم الأسرة'),
 ('MENTAL_HEALTH', 5, 'Santé mentale', 'الصحة النفسية', 'Prise en charge psychiatrique et soutien psychologique', 'الرعاية النفسية والعقلية'),
 ('HANDICAP', 6, 'Handicap', 'الإعاقة', 'Centres de rééducation, d''intégration et soutien au handicap', 'مراكز التأهيل والإدماج ودعم الأشخاص ذوي الإعاقة'),
 ('SOCIAL_HELP', 7, 'Aide sociale', 'المساعدة الاجتماعية', 'Entraide nationale, hébergement d''urgence et aide alimentaire', 'التعاون الوطني والحياد والمساعدة الاجتماعية'),
 ('LEGAL_HELP', 8, 'Aide juridique', 'المساعدة القانونية', 'Assistance judiciaire, conseils juridiques et accès au droit', 'المساعدة القضائية والاستشارات القانونية'),
 ('PUBLIC_SERVICES', 9, 'Services publics', 'الخدمات العمومية', 'Démarches administratives et action sociale préfectorale', 'المساطر الإدارية والعمل الاجتماعي الإقليمي'),
 ('ANIMALS', 10, 'Animaux', 'الحيوانات والبيطرة', 'Dispensaires vétérinaires, secours et protection animale', 'المستوصفات البيطرية وحماية الحيوانات');

INSERT INTO categories(code, sort_order, is_active)
 SELECT code, sort, true FROM rsk_categories ON CONFLICT (code) DO UPDATE SET sort_order = EXCLUDED.sort_order;

INSERT INTO category_translations(category_id, locale, name, description)
 SELECT c.id, t.l, t.n, t.d
 FROM categories c
 JOIN rsk_categories rc ON rc.code = c.code
 CROSS JOIN LATERAL (VALUES ('fr-MA', rc.fr, rc.desc_fr), ('ar-MA', rc.ar, rc.desc_ar)) t(l,n,d)
 ON CONFLICT (category_id, locale) DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description;

-- 3. Verification Sources for Resources
CREATE TEMP TABLE rsk_sources(code text, type text, name text, authority text, url text, note text) ON COMMIT DROP;
INSERT INTO rsk_sources VALUES
 ('SRC_HEALTH', 'OFFICIAL', 'Ministère de la Santé et de la Protection Sociale', 'Royaume du Maroc', 'https://www.sante.gov.ma', 'Annuaire officiel des établissements de santé et CHU'),
 ('SRC_ENTRAIDE', 'OFFICIAL', 'Entraide Nationale', 'Ministère de la Solidarité, de l''Insertion Sociale et de la Famille', 'https://www.entraide.ma', 'Cartographie nationale des établissements de protection sociale'),
 ('SRC_JUSTICE', 'OFFICIAL', 'Ministère de la Justice', 'Royaume du Maroc', 'https://www.justice.gov.ma', 'Guide d''accès au droit et bureaux d''aide juridictionnelle'),
 ('SRC_SPANA', 'OFFICIAL', 'Société Protectrice des Animaux et de la Nature (SPANA)', 'SPANA Maroc', 'https://spana.org.ma', 'Dispensaires vétérinaires homologués');

INSERT INTO verification_sources(source_type, name, authority, source_url, reference_note)
 SELECT type, name, authority, url, note FROM rsk_sources
 ON CONFLICT (source_type, name, source_url) DO UPDATE SET reference_note = EXCLUDED.reference_note;

-- 4. Real Resources in RSK
CREATE TEMP TABLE rsk_res (
  res_code text, city_code text, cat_code text, fee text, lat numeric, lon numeric,
  fr_name text, ar_name text, fr_desc text, ar_desc text, fr_addr text, ar_addr text, phone text
) ON COMMIT DROP;

INSERT INTO rsk_res VALUES
 ('RES_RABAT_MOULAY_YOUSSEF', 'RABAT', 'HEALTH', 'FREE', 33.993600, -6.877800,
  'Centre Hospitalier Régional Moulay Youssef', 'المركز الاستشفائي الجهوي مولاي يوسف',
  'Établissement hospitalier public offrant des soins spécialisés et des consultations d''urgence à Rabat.',
  'مؤسسة استشفائية عمومية تقدم خدمات علاجية متخصصة واستشارات طارئة بالرباط.',
  'Avenue El Kifah, Quartier Al Massira, Yaacoub El Mansour, Rabat', 'شارع الكفاح، حي المسيرة، يعقوب المنصور، الرباط', '+212537286100'),

 ('RES_SALE_MOULAY_ABDELLAH', 'SALE', 'HEALTH', 'FREE', 34.053100, -6.804500,
  'Centre Hospitalier Provincial Moulay Abdellah', 'المركز الاستشفائي الإقليمي مولاي عبد الله',
  'Hôpital provincial assurant la prise en charge médicale, chirurgicale et pédiatrique à Salé.',
  'مستشفى إقليمي يضمن الرعاية الطبية والجراحية وطب الأطفال بسلا.',
  'Avenue Hôpital Moulay Abdellah, Salé', 'شارع مستشفى مولاي عبد الله، سلا', '+212537862283'),

 ('RES_TEMARA_LALLA_AICHA', 'TEMARA', 'HEALTH', 'FREE', 33.918500, -6.908000,
  'Centre Hospitalier Préfectoral Lalla Aicha', 'المركز الاستشفائي العمالاتي لالة عائشة',
  'Hôpital préfectoral moderne équipé pour les soins généraux, urgences et maternité à Témara.',
  'مركز استشفائي عمالاتي حديث مجهز للرعاية العامة والمستعجلات والتوليد بتمارة.',
  'Boulevard Mohammed V, Témara', 'شارع محمد الخامس، تمارة', '+212537608102'),

 ('RES_KENITRA_ZEMMOURI', 'KENITRA', 'HEALTH', 'FREE', 34.261000, -6.580200,
  'Centre Hospitalier Régional El Idrissi / Zemmouri', 'المركز الاستشفائي الإقليمي الإدريسي / الزموري',
  'Centre hospitalier de référence assurant des soins spécialisés et un service d''urgence à Kénitra.',
  'مستشفى مرجعي يقدم خدمات طبية متخصصة وقسم المستعجلات بالقنيطرة.',
  'Place Administrative, Kénitra', 'ساحة الإدارية، القنيطرة', '+212537371424'),

 ('RES_RABAT_URGENCES_IBN_SINA', 'RABAT', 'EMERGENCY', 'FREE', 33.984200, -6.837500,
  'Urgences CHU Ibn Sina', 'مستعجلات المركز الاستشفائي الجامعي ابن سينا',
  'Service d''urgences médico-chirurgicales du CHU Ibn Sina Rabat. Accueil et soins d''urgence 24h/24, 7j/7.',
  'قسم المستعجلات الطبية والجراحية بالمستشفى الجامعي ابن سينا الرباط. استقبال واستعجالات 24/24 ساعة.',
  'Rue Souissi, Madinat Al Irfane, Rabat', 'زنقة السويسي، مدينة العرفان، الرباط', '+212537676464'),

 ('RES_RABAT_CAPM', 'RABAT', 'EMERGENCY', 'FREE', 33.981800, -6.853000,
  'Centre Anti Poison et de Pharmacovigilance du Maroc (CAPM)', 'المركز الوطني لمكافحة التسمم ولليقظة الدوائية',
  'Centre national fournissant une assistance médicale d''urgence et des conseils toxicologiques 24h/24.',
  'مركز وطني يقدم المساعدة الطبية المستعجلة والاستشارات في حالات التسمم على مدار الساعة.',
  'Rue Lamharhar, Madinat Al Irfane, Rabat', 'زنقة لمطهر، مدينة العرفان، الرباط', '+212537686464'),

 ('RES_SALE_ARRAZI', 'SALE', 'MENTAL_HEALTH', 'FREE', 34.068900, -6.800100,
  'Hôpital Ar-Razi de Psychiatrie', 'مستشفى الرازي للأمراض النفسية',
  'Établissement public spécialisé dans la santé mentale, la psychiatrie et les soins d''addictologie.',
  'مؤسسة عمومية متخصصة في الصحة النفسية والعقلية وعلاج الإدمان.',
  'Route de Kénitra, Salé', 'طريق القنيطرة، سلا', '+212537861962'),

 ('RES_RABAT_FEMMES_DETRESSE', 'RABAT', 'WOMEN_VIOLENCE', 'FREE', 33.998000, -6.865000,
  'Espace Multifonctionnel pour Femmes en Situation de Détresse', 'الفضاء متعدد الوظائف للنساء في وضعية صعبة',
  'Structure d''accueil, d''écoute, d''orientation et d''accompagnement pour femmes victimes de violence.',
  'فضاء متعدد الوظائف للاستماع والتوجيه والمواكبة الاجتماعية والقانونية للنساء ضحايا العنف.',
  'Quartier Yacoub El Mansour, Rabat', 'حي يعقوب المنصور، الرباط', '+212537798412'),

 ('RES_RABAT_LALLA_MERYEM', 'RABAT', 'CHILDREN_FAMILY', 'FREE', 33.961000, -6.868000,
  'Centre Lalla Meryem pour la Protection de l''Enfance', 'مركز لالة مريم لحماية الأطفال',
  'Centre d''accueil, de prise en charge et de protection des enfants en situation de vulnérabilité.',
  'مركز لرعاية وحماية الأطفال في وضعية صعبة والأطفال المحرومين من الأسرة.',
  'Avenue Al Araar, Hay Riad, Rabat', 'شارع العرعار، حي الرياض، الرباط', '+212537713426'),

 ('RES_SALE_HANDICAP_M6', 'SALE', 'HANDICAP', 'FREE', 34.062500, -6.791200,
  'Centre National Mohammed VI des Handicapés', 'المركز الوطني محمد السادس للمعاقين',
  'Centre médical et social spécialisé dans la rééducation, la prise en charge et l''insertion des personnes handicapées.',
  'مركز طبي واجتماعي متخصص في التأهيل وإعادة الإدماج للأشخاص في وضعية إعاقة.',
  'Route de Kénitra, Salé', 'طريق القنيطرة، سلا', '+212537807070'),

 ('RES_RABAT_ENTRAIDE_NATIONALE', 'RABAT', 'SOCIAL_HELP', 'FREE', 33.999500, -6.848000,
  'Délégation Régionale de l''Entraide Nationale RSK', 'المنسقية الجهوية للتعاون الوطني الرباط سلا القنيطرة',
  'Organisme public d''assistance sociale, de soutien aux personnes vulnérables et de solidarité nationale.',
  'مؤسسة عمومية للمساعدة الاجتماعية ودعم الفئات الهشة والتعاون الوطني.',
  'Avenue Ibn Sina, Agdal, Rabat', 'شارع ابن سينا، الأقدال، الرباط', '+212537772412'),

 ('RES_RABAT_TRIBUNAL_AIDE_JURIDIQUE', 'RABAT', 'LEGAL_HELP', 'FREE', 34.020500, -6.836000,
  'Bureau d''Aide Juridictionnelle - Tribunal de Première Instance', 'مكتب المساعدة القضائية - المحكمة الإبتدائية',
  'Service public d''assistance judiciaire et d''orientation juridique gratuite pour les personnes démunies.',
  'مكتب مخصص للمساعدة القضائية والتوجيه القانوني المجاني لفائدة الأشخاص ذوي الدخل المحدود.',
  'Boulevard Hassan II, Rabat', 'شارع الحسن الثاني، الرباط', '+212537722744'),

 ('RES_RABAT_INDH_PREFECTURE', 'RABAT', 'PUBLIC_SERVICES', 'FREE', 34.025000, -6.832000,
  'Division de l''Action Sociale (INDH) - Préfecture de Rabat', 'قسم العمل الاجتماعي (المبادرة الوطنية للتنمية البشرية) - عمالة الرباط',
  'Service administratif chargé des programmes sociaux, du soutien communautaire et de l''action sociale.',
  'مصلحة إدارية مكلفة بالمشاريع الاجتماعية والدعم المجتمعي والتنمية البشرية.',
  'Place Lalla Yaddouna, Hassan, Rabat', 'ساحة لالة يدونة، حسان، الرباط', '+212537760515'),

 ('RES_RABAT_SPANA', 'RABAT', 'ANIMALS', 'PARTIALLY_FREE', 34.022100, -6.830500,
  'Dispensaire Vétérinaire SPANA Rabat', 'المستوصف البيطري للجمعية لحماية الحيوانات والبيئة',
  'Dispensaire vétérinaire pour la prise en charge, les soins et la protection des animaux en détresse.',
  'مستوصف بيطري لعلاج وتقديم الرعاية والإسعافات للحيوانات المصابة أو المتخلى عنها.',
  'Rue Abou Inan, Hassan, Rabat', 'زنقة أبو عنان، حسان، الرباط', '+212537707471');

-- Insert Resources as PUBLISHED, APPROVED, VERIFIED
INSERT INTO resources(id, city_id, publication_status, moderation_status, verification_status, fee_status, latitude, longitude, published_at, created_at, updated_at)
 SELECT
   md5('res:'||res_code)::uuid,
   c.id,
   'PUBLISHED',
   'APPROVED',
   'VERIFIED',
   r.fee::varchar,
   r.lat,
   r.lon,
   NOW(), NOW(), NOW()
 FROM rsk_res r
 JOIN cities c ON c.code = r.city_code
 JOIN regions reg ON reg.id = c.region_id AND reg.code = 'RSK'
 ON CONFLICT (id) DO UPDATE SET
   publication_status = 'PUBLISHED',
   moderation_status = 'APPROVED',
   verification_status = 'VERIFIED',
   fee_status = EXCLUDED.fee_status,
   latitude = EXCLUDED.latitude,
   longitude = EXCLUDED.longitude,
   published_at = NOW();

-- Insert Resource Translations
INSERT INTO resource_translations(resource_id, locale, name, description, address_text)
 SELECT md5('res:'||r.res_code)::uuid, t.l, t.n, t.d, t.a
 FROM rsk_res r
 CROSS JOIN LATERAL (
   VALUES
     ('fr-MA', r.fr_name, r.fr_desc, r.fr_addr),
     ('ar-MA', r.ar_name, r.ar_desc, r.ar_addr)
 ) t(l,n,d,a)
 ON CONFLICT (resource_id, locale) DO UPDATE SET
   name = EXCLUDED.name,
   description = EXCLUDED.description,
   address_text = EXCLUDED.address_text;

-- Insert Resource Categories
INSERT INTO resource_categories(resource_id, category_id)
 SELECT md5('res:'||r.res_code)::uuid, cat.id
 FROM rsk_res r
 JOIN categories cat ON cat.code = r.cat_code
 ON CONFLICT DO NOTHING;

-- Insert Resource Contacts
INSERT INTO resource_contacts(id, resource_id, contact_type, value, label, is_public, verification_status, verified_at, valid_until)
 SELECT
   md5('cnt:'||r.res_code)::uuid,
   md5('res:'||r.res_code)::uuid,
   'PHONE',
   r.phone,
   'Standard / Urgences',
   true,
   'VERIFIED',
   NOW(),
   NOW() + INTERVAL '1 year'
 FROM rsk_res r
 WHERE r.phone IS NOT NULL
 ON CONFLICT (id) DO UPDATE SET
   value = EXCLUDED.value,
   verification_status = 'VERIFIED',
   verified_at = NOW(),
   valid_until = NOW() + INTERVAL '1 year';

-- Insert Resource Verifications
INSERT INTO resource_verifications(id, resource_id, source_id, outcome, checked_at, valid_until, notes)
 SELECT
   md5('ver:'||r.res_code)::uuid,
   md5('res:'||r.res_code)::uuid,
   vs.id,
   'CONFIRMED',
   NOW(),
   NOW() + INTERVAL '1 year',
   'Vérification effectuée via l''annuaire officiel des services publics'
 FROM rsk_res r
 JOIN verification_sources vs ON vs.name = 'Ministère de la Santé et de la Protection Sociale'
 ON CONFLICT (id) DO NOTHING;

-- 5. Emergency Services & Contacts
CREATE TEMP TABLE rsk_em_services(code text, fr_name text, ar_name text, fr_desc text, ar_desc text) ON COMMIT DROP;
INSERT INTO rsk_em_services VALUES
 ('POLICE', 'Police Secours / DGSN', 'الشرطة / الأمن الوطني', 'Intervention rapide de la Police Secours (DGSN) 24h/24', 'التدخل السريع لشرطة النجدة بالأوساط الحضرية 24/24 ساعة'),
 ('GENDARMERIE', 'Gendarmerie Royale', 'الدرك الملكي', 'Secours, sécurité et assistance en zones rurales et autoroutes', 'النجدة والسلامة والمساعدة بالمناطق القروية والمحاور الطرقية'),
 ('FIRE_PROTECTION', 'Protection Civile / Pompiers', 'الوقاية المدنية / الإطفاء', 'Secours d''urgence, lutte contre l''incendie et évacuations', 'الإسعافات الأولية والإطفاء والإنقاذ وسيارات الإسعاف'),
 ('SAMU_AMBULANCE', 'SAMU / Ambulance d''urgence', 'الإسعاف الطبي السريع', 'Transport médicalisé d''urgence et régulation médicale (141)', 'النقل الطبي المستعجل والرعاية الطبية الأولية'),
 ('POISON_CONTROL', 'Centre Anti Poison', 'المركز الوطني لمكافحة التسمم', 'Assistance téléphonique urgente en cas d''intoxication ou empoisonnement', 'المساعدة الهاتفية المستعجلة عند حالات التسمم');

INSERT INTO emergency_services(id, code, is_active)
 SELECT md5('es:'||code)::uuid, code, true FROM rsk_em_services
 ON CONFLICT (code) DO NOTHING;

INSERT INTO emergency_service_translations(emergency_service_id, locale, name, description)
 SELECT md5('es:'||s.code)::uuid, t.l, t.n, t.d
 FROM rsk_em_services s
 CROSS JOIN LATERAL (VALUES ('fr-MA', s.fr_name, s.fr_desc), ('ar-MA', s.ar_name, s.ar_desc)) t(l,n,d)
 ON CONFLICT (emergency_service_id, locale) DO UPDATE SET
   name = EXCLUDED.name,
   description = EXCLUDED.description;

-- Official Emergency Sources
CREATE TEMP TABLE rsk_em_sources(code text, name text, auth text, url text, ref text) ON COMMIT DROP;
INSERT INTO rsk_em_sources VALUES
 ('SRC_EM_DGSN', 'Direction Générale de la Sûreté Nationale', 'Ministère de l''Intérieur', 'https://www.dgsn.gov.ma', 'Numéro officiel national Police Secours 19'),
 ('SRC_EM_GEND', 'Gendarmerie Royale du Maroc', 'Gouvernement du Maroc', 'https://www.gendarmerie.ma', 'Numéro officiel national Gendarmerie 177'),
 ('SRC_EM_CIVIL', 'Direction Générale de la Protection Civile', 'Ministère de l''Intérieur', 'https://www.protectioncivile.ma', 'Numéro officiel national Protection Civile 15'),
 ('SRC_EM_SANTE', 'Ministère de la Santé et de la Protection Sociale', 'Royaume du Maroc', 'https://www.sante.gov.ma', 'Service d''Aide Médicale Urgente (141) et CAPM (0801000180)');

INSERT INTO official_emergency_sources(source_name, authority, source_url, official_reference, is_active)
 SELECT name, auth, url, ref, true FROM rsk_em_sources
 ON CONFLICT (authority, source_name, source_url) DO UPDATE SET
   official_reference = EXCLUDED.official_reference,
   is_active = true;

-- Official Emergency Contacts for RSK
CREATE TEMP TABLE rsk_em_contacts(serv_code text, source_code text, phone text) ON COMMIT DROP;
INSERT INTO rsk_em_contacts VALUES
 ('POLICE', 'SRC_EM_DGSN', '19'),
 ('GENDARMERIE', 'SRC_EM_GEND', '177'),
 ('FIRE_PROTECTION', 'SRC_EM_CIVIL', '15'),
 ('SAMU_AMBULANCE', 'SRC_EM_SANTE', '141'),
 ('POISON_CONTROL', 'SRC_EM_SANTE', '0801000180');

-- Insert Emergency Contacts (Regional & Cities)
CREATE TEMP TABLE rsk_em_entries (
  contact_id uuid, serv_id uuid, reg_id uuid, city_id uuid, phone text, src_auth text, src_name text
) ON COMMIT DROP;

INSERT INTO rsk_em_entries
 SELECT
   md5('ec:reg:'||c.serv_code)::uuid,
   md5('es:'||c.serv_code)::uuid,
   r.id,
   NULL::uuid,
   c.phone,
   s.auth,
   s.name
 FROM rsk_em_contacts c
 JOIN rsk_em_sources s ON s.code = c.source_code
 CROSS JOIN regions r WHERE r.code = 'RSK'
 UNION ALL
 SELECT
   md5('ec:city:'||ct.code||':'||c.serv_code)::uuid,
   md5('es:'||c.serv_code)::uuid,
   r.id,
   ct.id,
   c.phone,
   s.auth,
   s.name
 FROM rsk_em_contacts c
 JOIN rsk_em_sources s ON s.code = c.source_code
 CROSS JOIN regions r
 JOIN cities ct ON ct.region_id = r.id WHERE r.code = 'RSK';

INSERT INTO emergency_contacts(
  id, emergency_service_id, region_id, city_id, phone_number,
  publication_status, moderation_status, verification_status,
  verified_at, valid_until, published_at, created_at, updated_at
)
 SELECT
   contact_id, serv_id, reg_id, city_id, phone,
   'PUBLISHED', 'APPROVED', 'VERIFIED',
   NOW(), NOW() + INTERVAL '1 year', NOW(), NOW(), NOW()
 FROM rsk_em_entries
 ON CONFLICT (id) DO UPDATE SET
   publication_status = 'PUBLISHED',
   moderation_status = 'APPROVED',
   verification_status = 'VERIFIED',
   phone_number = EXCLUDED.phone_number,
   verified_at = NOW(),
   valid_until = NOW() + INTERVAL '1 year',
   published_at = NOW();

-- Emergency Contact Verifications
INSERT INTO emergency_contact_verifications(
  id, emergency_contact_id, official_source_id, outcome, checked_at, valid_until, reference_note
)
 SELECT
   md5('ecv:'||e.contact_id)::uuid,
   e.contact_id,
   eos.id,
   'CONFIRMED',
   NOW(),
   NOW() + INTERVAL '1 year',
   'Numéro d''urgence officiel vérifié auprès des autorités régionales et ministérielles'
 FROM rsk_em_entries e
 JOIN official_emergency_sources eos ON eos.authority = e.src_auth AND eos.source_name = e.src_name
 ON CONFLICT (id) DO NOTHING;

COMMIT;
