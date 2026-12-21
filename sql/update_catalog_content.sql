USE tide_mall;

-- 对齐使用实际商品配图的原始演示商品详情，保留商品 ID 和价格。
UPDATE t_product SET description='红黑格纹、长袖和纽扣开襟，适合搭配牛仔裤或作为外搭。' WHERE id=1 AND name='复古红黑格纹衬衫' AND image='/img/1.png';
UPDATE t_product SET description='蓝黑小格纹长袖衬衫，可单穿，也适合作为日常叠搭。' WHERE id=2 AND name='经典蓝黑格纹衬衫' AND image='/img/2.png';
UPDATE t_product SET description='蓝绿格纹与长袖开襟设计，适合搭配宽松裤装。' WHERE id=3 AND name='日系蓝绿格纹衬衫' AND image='/img/3.png';
UPDATE t_product SET description='深蓝底搭配浅蓝热带花卉印花，适合夏季休闲穿搭。' WHERE id=4 AND name='日系碎花短袖衬衫' AND image='/img/4.png';
UPDATE t_product SET description='纯白短袖搭配 V 形领口，适合单穿或打底。' WHERE id=5 AND name='极简纯白V领T恤' AND image='/img/5.png';
UPDATE t_product SET description='高饱和红色短袖，搭配 V 形领口。' WHERE id=6 AND name='街头红色V领T恤' AND image='/img/6.png';
UPDATE t_product SET description='白色衣身与黑色插肩袖形成撞色，领口带纽扣。' WHERE id=7 AND name='机能黑白插肩T恤' AND image='/img/7.png';
UPDATE t_product SET description='紫色短袖正面带字母印花，可为复古搭配加入亮色。' WHERE id=8 AND name='复古字母印花T恤' AND image='/img/8.png';
UPDATE t_product SET description='白色短袖正面有灰黑色图案，适合搭配运动裤。' WHERE id=9 AND name='极简白色运动T恤' AND image='/img/9.png';
UPDATE t_product SET description='卡其色短款夹克，立领和多口袋设计。' WHERE id=10 AND name='机能卡其工装夹克' AND image='/img/10.png';
UPDATE t_product SET description='紫色连帽外套，拉链开襟，适合做机能风外搭。' WHERE id=11 AND name='机能紫色冲锋衣' AND image='/img/11.png';
UPDATE t_product SET description='黑色连帽外套，拉链与拼接细节突出街头风格。' WHERE id=12 AND name='街头酷黑连帽外套' AND image='/img/12.png';
UPDATE t_product SET description='藏蓝中长款外套，搭配浅色内搭更能凸显深蓝轮廓。' WHERE id=13 AND name='日系藏蓝长风衣' AND image='/img/13.png';
UPDATE t_product SET description='红、白、黑撞色高帮鞋，搭配白色中底。' WHERE id=14 AND name='国潮红黑篮球鞋' AND image='/img/14.png';
UPDATE t_product SET description='白色鞋面配深绿色鞋底，采用复古棒球钉鞋造型。' WHERE id=15 AND name='复古白绿运动鞋' AND image='/img/15.png';
UPDATE t_product SET description='黄色鞋面搭配蓝色细节和厚实鞋底。' WHERE id=16 AND name='未来感撞色球鞋' AND image='/img/16.png';
UPDATE t_product SET description='白色低帮鞋，鞋侧与鞋跟带红色点缀。' WHERE id=17 AND name='极简白红休闲鞋' AND image='/img/17.png';
UPDATE t_product SET description='白色鞋面搭配红色鞋底细节，具有厚底轮廓。' WHERE id=18 AND name='街头白红厚底鞋' AND image='/img/18.png';
UPDATE t_product SET description='深蓝方形手提包，配双提手，适合日常通勤搭配。' WHERE id=19 AND name='机能深蓝手提包' AND image='/img/19.png';
UPDATE t_product SET description='棕色手提包，弧形包身与双提手延续复古风格。' WHERE id=20 AND name='复古棕色真皮包' AND image='/img/20.png';
UPDATE t_product SET description='黑色方形包身、双提手和简洁线条。' WHERE id=21 AND name='极简黑色方型包' AND image='/img/21.png';
UPDATE t_product SET description='白色翻盖双肩包，搭配浅色扣带。' WHERE id=22 AND name='日系白色双肩包' AND image='/img/22.png';
UPDATE t_product SET description='方形框架配深色镜片，适合日常复古穿搭。' WHERE id=23 AND name='复古黑框墨镜' AND image='/img/23.png';
UPDATE t_product SET description='一体式银色反光镜片，搭配深色镜腿。' WHERE id=24 AND name='未来感银白墨镜' AND image='/img/24.png';

-- 旧版演示发售保留了商品替换之前的标题。
UPDATE t_drop d JOIN t_product p ON p.id=d.product_id
SET d.title=CONCAT(p.name, ' · 限量发售')
WHERE (d.id=1 AND d.title='龙鳞刺绣卫衣 · 限量首发' AND p.name='复古红黑格纹衬衫')
   OR (d.id=2 AND d.title='机能工装冲锋衣 · 秋冬限定' AND p.name='极简纯白V领T恤')
   OR (d.id=3 AND d.title='未来感银色夹克 · 联名款' AND p.name='日系白色双肩包');

-- 旧版种子图文与商品改款后脱节，保留动态及互动记录。
UPDATE t_post p JOIN t_product i ON i.id=14 AND i.name='国潮红黑篮球鞋'
SET p.images='/img/14.png', p.product_id=14
WHERE p.id=10 AND p.title='球鞋收藏｜这双红黑配色太好看了';
UPDATE t_post p JOIN t_product i ON i.id=4 AND i.name='日系碎花短袖衬衫'
SET p.images='/img/4.png', p.product_id=4
WHERE p.id=11 AND p.title='印花 T 恤怎么穿不土？';
UPDATE t_post p JOIN t_product i ON i.id=20 AND i.name='复古棕色真皮包'
SET p.images='/img/20.png', p.product_id=20
WHERE p.id=12 AND p.title='包治百病｜这只棕色真皮包太能装了';
UPDATE t_post_product pp JOIN t_post p ON p.id=pp.post_id
SET pp.product_id=p.product_id
WHERE (p.id=10 AND p.title='球鞋收藏｜这双红黑配色太好看了' AND pp.product_id=10 AND p.product_id=14)
   OR (p.id=11 AND p.title='印花 T 恤怎么穿不土？' AND pp.product_id IN (8,11) AND p.product_id=4)
   OR (p.id=12 AND p.title='包治百病｜这只棕色真皮包太能装了' AND pp.product_id=12 AND p.product_id=20);

UPDATE t_post
SET title='碎花短袖衬衫怎么搭？'
WHERE id=11 AND title='印花 T 恤怎么穿不土？' AND product_id=4 AND images='/img/4.png';
