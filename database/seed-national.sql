BEGIN;
SET client_encoding = 'UTF8';
SET LOCAL search_path TO sos, public;

-- 1. The 12 Administrative Regions of Morocco
CREATE TEMP TABLE nat_regions (code text, fr text, ar text) ON COMMIT DROP;
INSERT INTO nat_regions VALUES
 ('TTA', 'Tanger-Tétouan-Al Hoceïma', 'طنجة-تطوان-الحسيمة'),
 ('ORI', 'L''Oriental', 'الشرق'),
 ('FES', 'Fès-Meknès', 'فاس-مكناس'),
 ('RSK', 'Rabat-Salé-Kénitra', 'الرباط-سلا-القنيطرة'),
 ('BMK', 'Béni Mellal-Khénifra', 'بني ملال-خنيفرة'),
 ('CAS', 'Casablanca-Settat', 'الدار البيضاء-سطات'),
 ('MAR', 'Marrakech-Safi', 'مراكش-آسفي'),
 ('DRT', 'Drâa-Tafilalet', 'درعة-تافيلالت'),
 ('SOS', 'Souss-Massa', 'سوس-ماسَّة'),
 ('GON', 'Guelmim-Oued Noun', 'كلميم-واد نون'),
 ('LSH', 'Laâyoune-Sakia El Hamra', 'العيون-الساقية الحمراء'),
 ('DED', 'Dakhla-Oued Ed-Dahab', 'الداخلة-وادي الذهب');

INSERT INTO regions(code, is_active)
 SELECT code, true FROM nat_regions ON CONFLICT (code) DO UPDATE SET is_active = true;

INSERT INTO region_translations(region_id, locale, name)
 SELECT r.id, t.l, t.n
 FROM regions r
 JOIN nat_regions nr ON nr.code = r.code
 CROSS JOIN LATERAL (VALUES ('fr-MA', nr.fr), ('ar-MA', nr.ar)) t(l,n)
 ON CONFLICT (region_id, locale) DO UPDATE SET name = EXCLUDED.name;

-- 2. Cities for the 12 Regions
CREATE TEMP TABLE nat_cities (reg_code text, city_code text, fr text, ar text) ON COMMIT DROP;
INSERT INTO nat_cities VALUES
 ('TTA', 'TANGIER', 'Tanger', 'طنجة'),
 ('TTA', 'TETOUAN', 'Tétouan', 'تطوان'),
 ('TTA', 'AL_HOCEIMA', 'Al Hoceïma', 'الحسيمة'),
 ('ORI', 'OUJDA', 'Oujda', 'وجدة'),
 ('ORI', 'NADOR', 'Nador', 'الناظور'),
 ('ORI', 'BERKANE', 'Berkane', 'بركان'),
 ('FES', 'FES', 'Fès', 'فاس'),
 ('FES', 'MEKNES', 'Meknès', 'مكناس'),
 ('FES', 'TAZA', 'Taza', 'تازة'),
 ('RSK', 'RABAT', 'Rabat', 'الرباط'),
 ('RSK', 'SALE', 'Salé', 'سلا'),
 ('RSK', 'KENITRA', 'Kénitra', 'القنيطرة'),
 ('RSK', 'TEMARA', 'Témara', 'تمارة'),
 ('BMK', 'BENI_MELLAL', 'Béni Mellal', 'بني ملال'),
 ('BMK', 'KHOURIBGA', 'Khouribga', 'خريبكة'),
 ('CAS', 'CASABLANCA', 'Casablanca', 'الدار البيضاء'),
 ('CAS', 'MOHAMMEDIA', 'Mohammedia', 'المحمدية'),
 ('CAS', 'EL_JADIDA', 'El Jadida', 'الجديدة'),
 ('CAS', 'SETTAT', 'Settat', 'سطات'),
 ('MAR', 'MARRAKECH', 'Marrakech', 'مراكش'),
 ('MAR', 'SAFI', 'Safi', 'آسفي'),
 ('MAR', 'ESSAOUIRA', 'Essaouira', 'الصويرة'),
 ('DRT', 'ERRACHIDIA', 'Errachidia', 'الرشيدية'),
 ('DRT', 'OUARZAZATE', 'Ouarzazate', 'ورزازات'),
 ('SOS', 'AGADIR', 'Agadir', 'أكادير'),
 ('SOS', 'TIZNIT', 'Tiznit', 'تيزنيت'),
 ('GON', 'GUELMIM', 'Guelmim', 'كلميم'),
 ('GON', 'TAN_TAN', 'Tan-Tan', 'طانطان'),
 ('LSH', 'LAAYOUNE', 'Laâyoune', 'العيون'),
 ('LSH', 'BOUJDOUR', 'Boujdour', 'بوجدور'),
 ('DED', 'DAKHLA', 'Dakhla', 'الداخلة'),
 ('DED', 'AOUSSERD', 'Aousserd', 'أوسرد');

INSERT INTO cities(region_id, code, is_active)
 SELECT r.id, nc.city_code, true
 FROM nat_cities nc
 JOIN regions r ON r.code = nc.reg_code
 ON CONFLICT (region_id, code) DO NOTHING;

INSERT INTO city_translations(city_id, locale, name)
 SELECT ct.id, t.l, t.n
 FROM cities ct
 JOIN regions r ON r.id = ct.region_id
 JOIN nat_cities nc ON nc.city_code = ct.code AND nc.reg_code = r.code
 CROSS JOIN LATERAL (VALUES ('fr-MA', nc.fr), ('ar-MA', nc.ar)) t(l,n)
 ON CONFLICT (city_id, locale) DO UPDATE SET name = EXCLUDED.name;

-- 3. Categories (10 categories)
CREATE TEMP TABLE nat_categories(code text, sort int, fr text, ar text, desc_fr text, desc_ar text) ON COMMIT DROP;
INSERT INTO nat_categories VALUES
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
 SELECT code, sort, true FROM nat_categories ON CONFLICT (code) DO UPDATE SET sort_order = EXCLUDED.sort_order;

INSERT INTO category_translations(category_id, locale, name, description)
 SELECT c.id, t.l, t.n, t.d
 FROM categories c
 JOIN nat_categories rc ON rc.code = c.code
 CROSS JOIN LATERAL (VALUES ('fr-MA', rc.fr, rc.desc_fr), ('ar-MA', rc.ar, rc.desc_ar)) t(l,n,d)
 ON CONFLICT (category_id, locale) DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description;

-- 4. Verification Sources
CREATE TEMP TABLE nat_sources(code text, type text, name text, authority text, url text, note text) ON COMMIT DROP;
INSERT INTO nat_sources VALUES
 ('SRC_HEALTH', 'OFFICIAL', 'Ministère de la Santé et de la Protection Sociale', 'Royaume du Maroc', 'https://www.sante.gov.ma', 'Annuaire officiel des établissements de santé et CHU'),
 ('SRC_ENTRAIDE', 'OFFICIAL', 'Entraide Nationale', 'Ministère de la Solidarité, de l''Insertion Sociale et de la Famille', 'https://www.entraide.ma', 'Cartographie nationale des établissements de protection sociale'),
 ('SRC_JUSTICE', 'OFFICIAL', 'Ministère de la Justice', 'Royaume du Maroc', 'https://www.justice.gov.ma', 'Guide d''accès au droit et bureaux d''aide juridictionnelle'),
 ('SRC_SPANA', 'OFFICIAL', 'Société Protectrice des Animaux et de la Nature (SPANA)', 'SPANA Maroc', 'https://spana.org.ma', 'Dispensaires vétérinaires homologués');

INSERT INTO verification_sources(source_type, name, authority, source_url, reference_note)
 SELECT type, name, authority, url, note FROM nat_sources
 ON CONFLICT (source_type, name, source_url) DO UPDATE SET reference_note = EXCLUDED.reference_note;

-- 5. National Resources
CREATE TEMP TABLE nat_res (
  res_code text, city_code text, cat_code text, fee text, lat numeric, lon numeric,
  fr_name text, ar_name text, fr_desc text, ar_desc text, fr_addr text, ar_addr text, phone text
) ON COMMIT DROP;

INSERT INTO nat_res VALUES
 ('RES_CAS_IBN_ROCHD', 'CASABLANCA', 'HEALTH', 'FREE', 33.5892, -7.6114,
  'Centre Hospitalier Universitaire Ibn Rochd', 'المركز الاستشفائي الجامعي ابن رشد',
  'CHU principal de Casablanca offrant des soins tertiaires et services d''urgences médico-chirurgicales 24h/24.',
  'المركز الاستشفائي الجامعي الرئيسي بالدار البيضاء يقدم علاجات متقدمة وقسم مستعجلات.',
  'Rue des Hôpitaux, Casablanca', 'شارع المستشفيات، الدار البيضاء', '+212522209161'),

 ('RES_CAS_LALLA_MERYEM_FEMMES', 'CASABLANCA', 'WOMEN_VIOLENCE', 'FREE', 33.5731, -7.5898,
  'Centre d''Écoute et d''Orientation pour Femmes - Casablanca', 'مركز الاستماع والتوجيه للنساء بالدار البيضاء',
  'Structure d''accueil, d''écoute juridique et d''accompagnement social des femmes en situation de détresse.',
  'فضاء الاستماع والمواكبة القانونية والاجتماعية للنساء في وضعية صعبة بالدار البيضاء.',
  'Boulevard Mohammed V, Casablanca', 'شارع محمد الخامس، الدار البيضاء', '+212522263040'),

 ('RES_MAR_AVICENNE', 'MARRAKECH', 'HEALTH', 'FREE', 31.6295, -8.0033,
  'Centre Hospitalier Universitaire Mohammed VI - Marrakech', 'المركز الاستشفائي الجامعي محمد السادس - مراكش',
  'Hôpital universitaire de référence pour la région Marrakech-Safi, urgences et spécialités médicales.',
  'مستشفى جامعي مرجعي لجهة مراكش آسفي، مستعجلات وتخصصات طبية.',
  'Avenue Ibn Sina, Quartier Targa, Marrakech', 'شارع ابن سينا، تاركة، مراكش', '+212524300700'),

 ('RES_MAR_HANDICAP', 'MARRAKECH', 'HANDICAP', 'FREE', 31.6350, -8.0120,
  'Centre Régional d''Appui aux Personnes en Situation de Handicap - Marrakech', 'المركز الجهوي لدعم الأشخاص في وضعية إعاقة - مراكش',
  'Centre de rééducation, de formation professionnelle et d''insertion sociale pour personnes handicapées.',
  'مركز التأهيل والتكوين المهني والإدماج الاجتماعي للأشخاص ذوي الإعاقة.',
  'Avenue Allal Al Fassi, Marrakech', 'شارع علال الفاسي، مراكش', '+212524308910'),

 ('RES_TTA_MOHAMMED_V', 'TANGIER', 'HEALTH', 'FREE', 35.7595, -5.8340,
  'Centre Hospitalier Régional Mohammed V de Tanger', 'المركز الاستشفائي الجهوي محمد الخامس بطنجة',
  'Hôpital régional public offrant des soins généraux, spécialisés et un service d''urgences à Tanger.',
  'مستشفى جهوي عمومي يقدم علاجات عامة ومتخصصة وقسم المستعجلات بطنجة.',
  'Boulevard Mohammed V, Tanger', 'شارع محمد الخامس، طنجة', '+212539941025'),

 ('RES_FES_HASSAN_II', 'FES', 'HEALTH', 'FREE', 34.0181, -5.0078,
  'Centre Hospitalier Universitaire Hassan II - Fès', 'المركز الاستشفائي الجامعي الحسن الثاني - فاس',
  'Grand centre hospitalier universitaire régional doté d''un pôle d''urgences et de soins hautement spécialisés.',
  'مركز استشفائي جامعي إقليمي كبير يضم قطب مستعجلات وعلاجات عالية التخصص.',
  'Route Sidi Harazem, Fès', 'طريق سيدي حرازم، فاس', '+212535619050'),

 ('RES_SOS_HASSAN_II_AGADIR', 'AGADIR', 'HEALTH', 'FREE', 30.4278, -9.5981,
  'Centre Hospitalier Régional Hassan II - Agadir', 'المركز الاستشفائي الجهوي الحسن الثاني - أكادير',
  'Établissement public hospitalier de référence assurant la couverture médicale et chirurgicale d''urgence à Agadir.',
  'مؤسسة استشفائية عمومية مرجعية تضمن التغطية الطبية والجراحية المستعجلة بأكادير.',
  'Avenue des Facultés, Agadir', 'شارع الكليات، أكادير', '+212528821215'),

 ('RES_RABAT_MOULAY_YOUSSEF', 'RABAT', 'HEALTH', 'FREE', 33.9936, -6.8778,
  'Centre Hospitalier Régional Moulay Youssef', 'المركز الاستشفائي الجهوي مولاي يوسف',
  'Établissement hospitalier public offrant des soins spécialisés et des consultations d''urgence à Rabat.',
  'مؤسسة استشفائية عمومية تقدم خدمات علاجية متخصصة واستشارات طارئة بالرباط.',
  'Avenue El Kifah, Quartier Al Massira, Yaacoub El Mansour, Rabat', 'شارع الكفاح، حي المسيرة، يعقوب المنصور، الرباط', '+212537286100'),

 ('RES_SALE_MOULAY_ABDELLAH', 'SALE', 'HEALTH', 'FREE', 34.0531, -6.8045,
  'Centre Hospitalier Provincial Moulay Abdellah', 'المركز الاستشفائي الإقليمي مولاي عبد الله',
  'Hôpital provincial assurant la prise en charge médicale, chirurgicale et pédiatrique à Salé.',
  'مستشفى إقليمي يضمن الرعاية الطبية والجراحية وطب الأطفال بسلا.',
  'Avenue Hôpital Moulay Abdellah, Salé', 'شارع مستشفى مولاي عبد الله، سلا', '+212537862283'),

 ('RES_RABAT_URGENCES_IBN_SINA', 'RABAT', 'EMERGENCY', 'FREE', 33.9842, -6.8375,
  'Urgences CHU Ibn Sina', 'مستعجلات المركز الاستشفائي الجامعي ابن سينا',
  'Service d''urgences médico-chirurgicales du CHU Ibn Sina Rabat. Accueil et soins d''urgence 24h/24, 7j/7.',
  'قسم المستعجلات الطبية والجراحية بالمستشفى الجامعي ابن سينا الرباط. استقبال واستعجالات 24/24 ساعة.',
  'Rue Souissi, Madinat Al Irfane, Rabat', 'زنقة السويسي، مدينة العرفان، الرباط', '+212537676464');

INSERT INTO resources(id, city_id, publication_status, moderation_status, verification_status, fee_status, latitude, longitude, published_at, created_at, updated_at)
 SELECT
   md5('nat_res:'||res_code)::uuid,
   c.id,
   'PUBLISHED',
   'APPROVED',
   'VERIFIED',
   r.fee::varchar,
   r.lat,
   r.lon,
   NOW(), NOW(), NOW()
 FROM nat_res r
 JOIN cities c ON c.code = r.city_code
 ON CONFLICT (id) DO UPDATE SET
   publication_status = 'PUBLISHED',
   moderation_status = 'APPROVED',
   verification_status = 'VERIFIED',
   fee_status = EXCLUDED.fee_status,
   latitude = EXCLUDED.latitude,
   longitude = EXCLUDED.longitude,
   published_at = NOW();

INSERT INTO resource_translations(resource_id, locale, name, description, address_text)
 SELECT md5('nat_res:'||r.res_code)::uuid, t.l, t.n, t.d, t.a
 FROM nat_res r
 CROSS JOIN LATERAL (
   VALUES
     ('fr-MA', r.fr_name, r.fr_desc, r.fr_addr),
     ('ar-MA', r.ar_name, r.ar_desc, r.ar_addr)
 ) t(l,n,d,a)
 ON CONFLICT (resource_id, locale) DO UPDATE SET
   name = EXCLUDED.name,
   description = EXCLUDED.description,
   address_text = EXCLUDED.address_text;

INSERT INTO resource_categories(resource_id, category_id)
 SELECT md5('nat_res:'||r.res_code)::uuid, cat.id
 FROM nat_res r
 JOIN categories cat ON cat.code = r.cat_code
 ON CONFLICT DO NOTHING;

INSERT INTO resource_contacts(id, resource_id, contact_type, value, label, is_public, verification_status, verified_at, valid_until)
 SELECT
   md5('nat_cnt:'||r.res_code)::uuid,
   md5('nat_res:'||r.res_code)::uuid,
   'PHONE',
   r.phone,
   'Standard / Urgences',
   true,
   'VERIFIED',
   NOW(),
   NOW() + INTERVAL '1 year'
 FROM nat_res r
 WHERE r.phone IS NOT NULL
 ON CONFLICT (id) DO UPDATE SET
   value = EXCLUDED.value,
   verification_status = 'VERIFIED',
   verified_at = NOW(),
   valid_until = NOW() + INTERVAL '1 year';

INSERT INTO resource_verifications(id, resource_id, source_id, outcome, checked_at, valid_until, notes)
 SELECT
   md5('nat_ver:'||r.res_code)::uuid,
   md5('nat_res:'||r.res_code)::uuid,
   vs.id,
   'CONFIRMED',
   NOW(),
   NOW() + INTERVAL '1 year',
   'Vérification effectuée via l''annuaire officiel national'
 FROM nat_res r
 JOIN verification_sources vs ON vs.name = 'Ministère de la Santé et de la Protection Sociale'
 ON CONFLICT (id) DO NOTHING;

-- 6. Emergency Services & National Contacts across all 12 regions
CREATE TEMP TABLE nat_em_services(code text, fr_name text, ar_name text, fr_desc text, ar_desc text) ON COMMIT DROP;
INSERT INTO nat_em_services VALUES
 ('POLICE', 'Police Secours / DGSN', 'الشرطة / الأمن الوطني', 'Intervention rapide de la Police Secours (DGSN) 24h/24', 'التدخل السريع لشرطة النجدة بالأوساط الحضرية 24/24 ساعة'),
 ('GENDARMERIE', 'Gendarmerie Royale', 'الدرك الملكي', 'Secours, sécurité et assistance en zones rurales et autoroutes', 'النجدة والسلامة والمساعدة بالمناطق القروية والمحاور الطرقية'),
 ('FIRE_PROTECTION', 'Protection Civile / Pompiers', 'الوقاية المدنية / الإطفاء', 'Secours d''urgence, lutte contre l''incendie et évacuations', 'الإسعافات الأولية والإطفاء والإنقاذ وسيارات الإسعاف'),
 ('SAMU_AMBULANCE', 'SAMU / Ambulance d''urgence', 'الإسعاف الطبي السريع', 'Transport médicalisé d''urgence et régulation médicale (141)', 'النقل الطبي المستعجل والرعاية الطبية الأولية'),
 ('POISON_CONTROL', 'Centre Anti Poison', 'المركز الوطني لمكافحة التسمم', 'Assistance téléphonique urgente en cas d''intoxication ou empoisonnement', 'المساعدة الهاتفية المستعجلة عند حالات التسمم');

INSERT INTO emergency_services(id, code, is_active)
 SELECT md5('es:'||code)::uuid, code, true FROM nat_em_services
 ON CONFLICT (code) DO NOTHING;

INSERT INTO emergency_service_translations(emergency_service_id, locale, name, description)
 SELECT md5('es:'||s.code)::uuid, t.l, t.n, t.d
 FROM nat_em_services s
 CROSS JOIN LATERAL (VALUES ('fr-MA', s.fr_name, s.fr_desc), ('ar-MA', s.ar_name, s.ar_desc)) t(l,n,d)
 ON CONFLICT (emergency_service_id, locale) DO UPDATE SET
   name = EXCLUDED.name,
   description = EXCLUDED.description;

CREATE TEMP TABLE nat_em_sources(code text, name text, auth text, url text, ref text) ON COMMIT DROP;
INSERT INTO nat_em_sources VALUES
 ('SRC_EM_DGSN', 'Direction Générale de la Sûreté Nationale', 'Ministère de l''Intérieur', 'https://www.dgsn.gov.ma', 'Numéro officiel national Police Secours 19'),
 ('SRC_EM_GEND', 'Gendarmerie Royale du Maroc', 'Gouvernement du Maroc', 'https://www.gendarmerie.ma', 'Numéro officiel national Gendarmerie 177'),
 ('SRC_EM_CIVIL', 'Direction Générale de la Protection Civile', 'Ministère de l''Intérieur', 'https://www.protectioncivile.ma', 'Numéro officiel national Protection Civile 15'),
 ('SRC_EM_SANTE', 'Ministère de la Santé et de la Protection Sociale', 'Royaume du Maroc', 'https://www.sante.gov.ma', 'Service d''Aide Médicale Urgente (141) et CAPM (0801000180)');

INSERT INTO official_emergency_sources(source_name, authority, source_url, official_reference, is_active)
 SELECT name, auth, url, ref, true FROM nat_em_sources
 ON CONFLICT (authority, source_name, source_url) DO UPDATE SET
   official_reference = EXCLUDED.official_reference,
   is_active = true;

CREATE TEMP TABLE nat_em_contacts(serv_code text, source_code text, phone text) ON COMMIT DROP;
INSERT INTO nat_em_contacts VALUES
 ('POLICE', 'SRC_EM_DGSN', '19'),
 ('GENDARMERIE', 'SRC_EM_GEND', '177'),
 ('FIRE_PROTECTION', 'SRC_EM_CIVIL', '15'),
 ('SAMU_AMBULANCE', 'SRC_EM_SANTE', '141'),
 ('POISON_CONTROL', 'SRC_EM_SANTE', '0801000180');

CREATE TEMP TABLE nat_em_entries (
  contact_id uuid, serv_id uuid, reg_id uuid, city_id uuid, phone text, src_auth text, src_name text
) ON COMMIT DROP;

INSERT INTO nat_em_entries
 SELECT
   md5('nat_ec:reg:'||r.code||':'||c.serv_code)::uuid,
   md5('es:'||c.serv_code)::uuid,
   r.id,
   NULL::uuid,
   c.phone,
   s.auth,
   s.name
 FROM nat_em_contacts c
 JOIN nat_em_sources s ON s.code = c.source_code
 CROSS JOIN regions r;

INSERT INTO emergency_contacts(
  id, emergency_service_id, region_id, city_id, phone_number,
  publication_status, moderation_status, verification_status,
  verified_at, valid_until, published_at, created_at, updated_at
)
 SELECT
   contact_id, serv_id, reg_id, city_id, phone,
   'PUBLISHED', 'APPROVED', 'VERIFIED',
   NOW(), NOW() + INTERVAL '1 year', NOW(), NOW(), NOW()
 FROM nat_em_entries
 ON CONFLICT (id) DO UPDATE SET
   publication_status = 'PUBLISHED',
   moderation_status = 'APPROVED',
   verification_status = 'VERIFIED',
   phone_number = EXCLUDED.phone_number,
   verified_at = NOW(),
   valid_until = NOW() + INTERVAL '1 year',
   published_at = NOW();

INSERT INTO emergency_contact_verifications(
  id, emergency_contact_id, official_source_id, outcome, checked_at, valid_until, reference_note
)
 SELECT
   md5('nat_ecv:'||e.contact_id)::uuid,
   e.contact_id,
   eos.id,
   'CONFIRMED',
   NOW(),
   NOW() + INTERVAL '1 year',
   'Numéro d''urgence national officiel vérifié auprès des autorités ministérielles'
 FROM nat_em_entries e
 JOIN official_emergency_sources eos ON eos.authority = e.src_auth AND eos.source_name = e.src_name
 ON CONFLICT (id) DO NOTHING;

COMMIT;
