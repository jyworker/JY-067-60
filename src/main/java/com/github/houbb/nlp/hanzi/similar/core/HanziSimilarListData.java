package com.github.houbb.nlp.hanzi.similar.core;

import com.github.houbb.heaven.util.io.StreamUtil;
import com.github.houbb.heaven.util.lang.StringUtil;
import com.github.houbb.heaven.util.util.MapUtil;
import com.github.houbb.nlp.hanzi.similar.api.IHanziSimilarListData;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实现
 *
 * @since 1.3.0
 */
public class HanziSimilarListData implements IHanziSimilarListData {

    private static volatile Map<String, List<String>> map;


    @Override
    public List<String> similarList(String word) {
        if(MapUtil.isEmpty(map)) {
            initDataMap();
        }

        return map.get(word);
    }

    private void initDataMap() {
        if(MapUtil.isNotEmpty(map)) {
            return;
        }

        synchronized (HanziSimilarListData.class) {
            if(MapUtil.isEmpty(map)) {
                List<String> lines = StreamUtil.readAllLines("/hanzi_similar_list.txt");
                Map<String, List<String>> tempMap = new ConcurrentHashMap<>(lines.size());

                for(String line : lines) {
                    String[] words = line.split(" ");
                    List<String> list = StringUtil.toCharStringList(words[1]);
                    tempMap.put(words[0], list);
                }
                map = tempMap;
            }
        }
    }

}
