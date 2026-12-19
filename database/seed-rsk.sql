-- Local identifiers only. Names and regional coverage:
-- https://www.hcp.ma/region-rabat/docs/docs/Region%20RSK-3.pdf
-- https://www.hcp.ma/file/229633/
-- Institutions and cities, CHU Ibn Sina, March 2025. No claim of current availability.
-- https://churabat.ma/actualites/visites-daccompagnement-pour-une-meilleure-coordination-des-structures-de-sante-de-la-region-rsk/
-- Arabic institution labels are editorial translations. Health is a local taxonomy.
BEGIN;
SET LOCAL search_path TO sos, public;
INSERT INTO regions(code) VALUES ('RSK') ON CONFLICT DO NOTHING;
INSERT INTO region_translations(region_id,locale,name)
 SELECT id,l,n FROM regions CROSS JOIN (VALUES ('fr-MA','Rabat-Salé-Kénitra'),('ar-MA','الرباط-سلا-القنيطرة')) t(l,n)
 WHERE code='RSK' ON CONFLICT DO NOTHING;
CREATE TEMP TABLE rsk(city text,fr text,ar text,title text,title_ar text) ON COMMIT DROP;
INSERT INTO rsk VALUES
 ('RABAT','Rabat','الرباط','Centre Hospitalier Moulay Youssef','المركز الاستشفائي مولاي يوسف'),
 ('SALE','Salé','سلا','Hôpital Moulay Abdellah','مستشفى مولاي عبد الله'),
 ('TEMARA','Témara','تمارة','Centre Hospitalier Préfectoral Lalla Aicha','المركز الاستشفائي لالة عائشة'),
 ('KENITRA','Kénitra','القنيطرة','Centre Hospitalier Zemmouri','المركز الاستشفائي الزموري');
INSERT INTO cities(region_id,code) SELECT id,city FROM regions CROSS JOIN rsk WHERE code='RSK' ON CONFLICT DO NOTHING;
CREATE TEMP VIEW local_rsk AS SELECT c.id,c.code,fr,ar,title,title_ar,md5('sos:chu:2025:'||city)::uuid rid
 FROM rsk JOIN cities c ON c.code=city JOIN regions r ON r.id=c.region_id WHERE r.code='RSK';
INSERT INTO city_translations(city_id,locale,name)
 SELECT id,l,n FROM local_rsk CROSS JOIN LATERAL (VALUES ('fr-MA',fr),('ar-MA',ar)) t(l,n) ON CONFLICT DO NOTHING;
INSERT INTO categories(code,sort_order) VALUES ('HEALTH',10) ON CONFLICT DO NOTHING;
INSERT INTO category_translations(category_id,locale,name)
 SELECT id,l,n FROM categories CROSS JOIN (VALUES ('fr-MA','Santé'),('ar-MA','الصحة')) t(l,n)
 WHERE code='HEALTH' ON CONFLICT DO NOTHING;
INSERT INTO resources(id,city_id,publication_status) SELECT rid,id,'DRAFT' FROM local_rsk ON CONFLICT DO NOTHING;
INSERT INTO resource_translations(resource_id,locale,name)
 SELECT rid,l,n FROM local_rsk CROSS JOIN LATERAL (VALUES ('fr-MA',title),('ar-MA',title_ar)) t(l,n) ON CONFLICT DO NOTHING;
INSERT INTO resource_categories(resource_id,category_id) SELECT rid,c.id FROM local_rsk CROSS JOIN categories c WHERE c.code='HEALTH' ON CONFLICT DO NOTHING;
DROP VIEW local_rsk;
COMMIT;
