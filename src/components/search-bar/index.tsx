import React, { useState, useEffect, useRef } from 'react';
import { View, Text, Input } from '@tarojs/components';
import Taro from '@tarojs/taro';
import { debounce } from '@/utils/format';
import { searchSuggestions } from '@/data/search';
import styles from './index.module.scss';

interface SearchBarProps {
  value?: string;
  placeholder?: string;
  disabled?: boolean;
  autoFocus?: boolean;
  showSuggestions?: boolean;
  showHistory?: boolean;
  showHotSearch?: boolean;
  maxSuggestions?: number;
  maxHistory?: number;
  maxHotSearch?: number;
  onSearch?: (keyword: string) => void;
  onChange?: (value: string) => void;
  onFocus?: () => void;
  onBlur?: () => void;
  onClear?: () => void;
}

const SearchBar: React.FC<SearchBarProps> = ({
  value = '',
  placeholder = '搜索视频、用户、标签',
  disabled = false,
  autoFocus = false,
  showSuggestions = true,
  showHistory = true,
  showHotSearch = true,
  maxSuggestions = 5,
  maxHistory = 10,
  maxHotSearch = 10,
  onSearch,
  onChange,
  onFocus,
  onBlur,
  onClear
}) => {
  const [inputValue, setInputValue] = useState(value);
  const [showSuggestionsPanel, setShowSuggestionsPanel] = useState(false);
  const [suggestions, setSuggestions] = useState<string[]>([]);
  const [showHistoryPanel, setShowHistoryPanel] = useState(false);
  const [showHotPanel, setShowHotPanel] = useState(false);
  const [focused, setFocused] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);
  const searchRef = useRef<HTMLDivElement>(null);

  // 搜索建议
  const handleSearch = debounce((keyword: string) => {
    if (keyword.trim()) {
      const results = searchSuggestions(keyword).slice(0, maxSuggestions);
      setSuggestions(results);
      setShowSuggestionsPanel(true);
    } else {
      setShowSuggestionsPanel(false);
      setSuggestions([]);
    }
  }, 300);

  // 处理输入变化
  const handleInputChange = (e: any) => {
    const value = e.detail.value;
    setInputValue(value);
    onChange?.(value);
    
    if (showSuggestions) {
      handleSearch(value);
    }
  };

  // 处理搜索
  const handleSearchSubmit = () => {
    const keyword = inputValue.trim();
    if (keyword) {
      onSearch?.(keyword);
      setShowSuggestionsPanel(false);
      setShowHistoryPanel(false);
      setShowHotPanel(false);
    }
  };

  // 处理建议点击
  const handleSuggestionClick = (suggestion: string) => {
    setInputValue(suggestion);
    onChange?.(suggestion);
    setShowSuggestionsPanel(false);
    setSuggestions([]);
    
    // 自动搜索
    setTimeout(() => {
      handleSearchSubmit();
    }, 100);
  };

  // 处理清空
  const handleClear = () => {
    setInputValue('');
    onChange?.('');
    onClear?.();
    setShowSuggestionsPanel(false);
    setSuggestions([]);
  };

  // 处理焦点
  const handleFocus = () => {
    setFocused(true);
    onFocus?.();
    
    // 显示历史记录或热门搜索
    if (inputValue === '') {
      if (showHistory) {
        setShowHistoryPanel(true);
      } else if (showHotSearch) {
        setShowHotPanel(true);
      }
    }
  };

  // 处理失焦
  const handleBlur = () => {
    setFocused(false);
    onBlur?.();
    
    // 延迟隐藏建议面板
    setTimeout(() => {
      setShowSuggestionsPanel(false);
      setShowHistoryPanel(false);
      setShowHotPanel(false);
    }, 200);
  };

  // 点击外部关闭面板
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (searchRef.current && !searchRef.current.contains(event.target as Node)) {
        setShowSuggestionsPanel(false);
        setShowHistoryPanel(false);
        setShowHotPanel(false);
      }
    };

    document.addEventListener('mousedown', handleClickOutside);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, []);

  // 自动聚焦
  useEffect(() => {
    if (autoFocus && inputRef.current) {
      inputRef.current.focus();
    }
  }, [autoFocus]);

  // 更新外部值
  useEffect(() => {
    setInputValue(value);
  }, [value]);

  return (
    <View ref={searchRef} className={styles.searchBarContainer}>
      {/* 搜索栏 */}
      <View 
        className={`${styles.searchBar} ${disabled ? 'disabled' : ''}`}
      >
        <Input
          ref={inputRef}
          className={styles.searchInput}
          type='text'
          placeholder={placeholder}
          value={inputValue}
          disabled={disabled}
          onFocus={handleFocus}
          onBlur={handleBlur}
          onInput={handleInputChange}
          confirmType='search'
          onConfirm={handleSearchSubmit}
        />
        
        {inputValue && (
          <View 
            className={styles.clearButton}
            onClick={handleClear}
          >
            <Text className={styles.clearIcon}>×</Text>
          </View>
        )}
        
        <View 
          className={`${styles.searchButton} ${disabled || !inputValue ? 'disabled' : ''}`}
          onClick={handleSearchSubmit}
        >
            搜索
        </View>
      </View>
      
      {/* 建议面板 */}
      {showSuggestionsPanel && suggestions.length > 0 && (
        <View className={styles.searchSuggestions}>
          {suggestions.map((suggestion, index) => (
            <View 
              key={index}
              className={styles.suggestionItem}
              onClick={() => handleSuggestionClick(suggestion)}
            >
              <Text className={styles.suggestionIcon}>🔍</Text>
              <Text className={styles.suggestionText}>
                {suggestion.split('').map((char, i) => (
                  <span 
                    key={i}
                    className={inputValue && char.toLowerCase() === inputValue.toLowerCase() ? styles.suggestionHighlight : ''}
                  >
                    {char}
                  </span>
                ))}
              </Text>
            </View>
          ))}
        </View>
      )}
      
      {/* 搜索历史面板 */}
      {showHistoryPanel && (
        <View className={styles.searchSuggestions}>
          <View className={styles.searchHistory}>
            <View className={styles.historyHeader}>
              <Text className={styles.title}>搜索历史</Text>
              <View 
                className={styles.clearButton}
                onClick={() => {
                  Taro.showToast({
                    title: '搜索历史已清空',
                    icon: 'success'
                  });
                  setShowHistoryPanel(false);
                }}
              >
                清空
              </View>
            </View>
            
            {Array.from({ length: maxHistory }).map((_, index) => (
              <View 
                key={index}
                className={styles.historyItem}
                onClick={() => handleSuggestionClick(`搜索关键词${index + 1}`)}
              >
                <Text className={styles.historyIcon}>🕒</Text>
                <Text className={styles.historyText}>
                  搜索关键词{index + 1}
                </Text>
              </View>
            ))}
          </View>
        </View>
      )}
      
      {/* 热门搜索面板 */}
      {showHotPanel && (
        <View className={styles.searchSuggestions}>
          <View className={styles.hotSearch}>
            <Text className={styles.title}>热门搜索</Text>
            
            {Array.from({ length: maxHotSearch }).map((_, index) => (
              <View 
                key={index}
                className={styles.hotItem}
                onClick={() => handleSuggestionClick(`热门搜索${index + 1}`)}
              >
                <View className={`${styles.hotRank} ${index < 3 ? 'top' : ''}`}>
                  {index + 1}
                </View>
                <Text className={styles.hotText}>
                  热门搜索{index + 1}
                </Text>
                {index < 3 && (
                  <Text className={styles.hotTag}>HOT</Text>
                )}
              </View>
            ))}
          </View>
        </View>
      )}
    </View>
  );
};

export default SearchBar;