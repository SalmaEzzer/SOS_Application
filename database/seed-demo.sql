BEGIN;
DO $$ BEGIN
 IF current_database() <> 'sos_demo' THEN RAISE EXCEPTION 'Dedicated demo database required'; END IF;
END $$;
SET LOCAL search_path TO sos, public;
INSERT INTO regions(code) VALUES ('DEMO_RSK') ON CONFLICT DO NOTHING;
INSERT INTO region_translations(region_id,locale,name) SELECT id,'fr-MA','Rabat-Salé-Kénitra (démo)' FROM regions WHERE code='DEMO_RSK' ON CONFLICT DO NOTHING;
INSERT INTO cities(region_id,code) SELECT id,'DEMO_RABAT' FROM regions WHERE code='DEMO_RSK' ON CONFLICT DO NOTHING;
INSERT INTO city_translations(city_id,locale,name) SELECT id,'fr-MA','Rabat (démo)' FROM cities WHERE code='DEMO_RABAT' ON CONFLICT DO NOTHING;
CREATE TEMP TABLE demo_sos(n int,cat text,title text,fee text) ON COMMIT DROP;
-- Stable demo-only IDs with RFC variant bits for the shared contribution validators.
CREATE OR REPLACE FUNCTION pg_temp.demo_id(i integer) RETURNS uuid LANGUAGE sql IMMUTABLE AS $$
 SELECT ('d0000000-0000-4000-8000-'||lpad(i::text,12,'0'))::uuid
$$;
INSERT INTO demo_sos VALUES (1,'Pharmacies','Pharmacie Atlas','PAID'),(2,'Accueil social','Maison du partage','FREE'),(3,'Santé','Centre de santé Oasis','FREE'),(4,'Pharmacies','Pharmacie Jardin','PAID');
INSERT INTO categories(code,sort_order) SELECT 'DEMO_'||min(n),min(n) FROM demo_sos GROUP BY cat ON CONFLICT DO NOTHING;
INSERT INTO category_translations(category_id,locale,name) SELECT c.id,'fr-MA',d.cat||' (démo)' FROM categories c JOIN (SELECT cat,min(n) n FROM demo_sos GROUP BY cat) d ON c.code='DEMO_'||d.n ON CONFLICT DO NOTHING;
INSERT INTO resources(id,city_id,publication_status,moderation_status,published_at,latitude,longitude,fee_status) SELECT pg_temp.demo_id(n),c.id,'PUBLISHED','APPROVED',now(),34.02+n*.002,-6.84-n*.003,fee FROM demo_sos CROSS JOIN cities c WHERE c.code='DEMO_RABAT' ON CONFLICT DO NOTHING;
INSERT INTO resource_translations(resource_id,locale,name,description,address_text) SELECT pg_temp.demo_id(n),'fr-MA','[DÉMO] '||title,'Ressource fictive de démonstration. Aucun service réel.','Zone fictive '||n||', Rabat' FROM demo_sos ON CONFLICT DO NOTHING;
INSERT INTO resource_categories(resource_id,category_id) SELECT pg_temp.demo_id(d.n),c.id FROM demo_sos d JOIN categories c ON c.code='DEMO_'||(SELECT min(n) FROM demo_sos WHERE cat=d.cat) ON CONFLICT DO NOTHING;
INSERT INTO emergency_services(code) VALUES ('DEMO_ORIENTATION') ON CONFLICT DO NOTHING;
INSERT INTO emergency_service_translations(emergency_service_id,locale,name,description) SELECT id,'fr-MA','[DÉMO] Orientation','Service fictif sans numéro. Ne pas utiliser en urgence.' FROM emergency_services WHERE code='DEMO_ORIENTATION' ON CONFLICT DO NOTHING;
INSERT INTO region_translations(region_id,locale,name) SELECT id,'ar-MA','الرباط-سلا-القنيطرة (تجريبي)' FROM regions WHERE code='DEMO_RSK' ON CONFLICT DO NOTHING;
INSERT INTO city_translations(city_id,locale,name) SELECT id,'ar-MA','الرباط (تجريبي)' FROM cities WHERE code='DEMO_RABAT' ON CONFLICT DO NOTHING;
INSERT INTO category_translations(category_id,locale,name) SELECT id,'ar-MA','[تجريبي] '||CASE code WHEN 'DEMO_1' THEN 'صيدليات' WHEN 'DEMO_2' THEN 'استقبال اجتماعي' ELSE 'الصحة' END FROM categories WHERE code IN ('DEMO_1','DEMO_2','DEMO_3') ON CONFLICT DO NOTHING;
INSERT INTO resource_translations(resource_id,locale,name,description,address_text)
 SELECT pg_temp.demo_id(n),'ar-MA','[تجريبي] '||(ARRAY['صيدلية الأطلس','دار المشاركة','مركز الواحة الصحي','صيدلية الحديقة'])[n],'بيانات وهمية للتجربة فقط','منطقة تجريبية '||n FROM demo_sos ON CONFLICT DO NOTHING;
INSERT INTO emergency_service_translations(emergency_service_id,locale,name) SELECT id,'ar-MA','[تجريبي] التوجيه' FROM emergency_services WHERE code='DEMO_ORIENTATION' ON CONFLICT DO NOTHING;
COMMIT;