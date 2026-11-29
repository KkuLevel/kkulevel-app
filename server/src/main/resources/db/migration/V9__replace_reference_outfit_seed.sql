-- V5의 임시 시드를 #37에서 정한 기준 착장 15장과 구간 설명 문구로 바꿔요.
-- onboarding_ratings가 아직 없어서 예전 착장 행을 지워도 가리키는 곳이 없어요.

DELETE FROM reference_outfits;

-- 레벨마다 3장이에요. 레벨 2~5는 analysis/base_scores.csv에서 corrected가 기준 레벨 ±0.35 안이고 n ≥ 10인 착장을
-- sd가 작은 순서로 골랐어요. 레벨 5는 조건에 맞는 착장이 2장뿐이라 가장 가까운 pin_024(corrected 4.64)를 더했어요.
-- 레벨 1은 설문 점수가 없는 analysis/images의 pin_level1_1~3이에요.
-- 이웃한 두 착장의 레벨이 같지 않게 섞어서, 보여 주는 순서로 레벨을 짐작할 수 없게 했어요.
INSERT INTO reference_outfits (image_path, level, display_order) VALUES
    ('reference-outfits/pin_082.webp',      3, 1),
    ('reference-outfits/pin_097.webp',      5, 2),
    ('reference-outfits/pin_level1_3.webp', 1, 3),
    ('reference-outfits/pin_038.webp',      3, 4),
    ('reference-outfits/pin_051.webp',      4, 5),
    ('reference-outfits/pin_091.webp',      2, 6),
    ('reference-outfits/pin_024.webp',      5, 7),
    ('reference-outfits/pin_107.webp',      2, 8),
    ('reference-outfits/pin_level1_1.webp', 1, 9),
    ('reference-outfits/pin_077.webp',      4, 10),
    ('reference-outfits/pin_043.webp',      3, 11),
    ('reference-outfits/pin_027.webp',      5, 12),
    ('reference-outfits/pin_level1_2.webp', 1, 13),
    ('reference-outfits/pin_123.webp',      2, 14),
    ('reference-outfits/pin_113.webp',      4, 15);

UPDATE level_labels SET label = '동네 카페' WHERE level = 2;
UPDATE level_labels SET label = '친구랑 저녁 약속' WHERE level = 3;
UPDATE level_labels SET label = '데이트·소개팅' WHERE level = 4;
