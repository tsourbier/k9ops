import pluginVue from 'eslint-plugin-vue'
import tseslint from '@typescript-eslint/eslint-plugin'
import tsParser from '@typescript-eslint/parser'
import vueParser from 'vue-eslint-parser'

export default [
  {ignores: ['dist/**', 'node_modules/**', 'playwright-report/**']},
  ...pluginVue.configs['flat/recommended'],
  {
    files: ['**/*.vue'],
    languageOptions: {
      parser: vueParser,
      parserOptions: {parser: tsParser, sourceType: 'module', extraFileExtensions: ['.vue']}
    },
    plugins: {'@typescript-eslint': tseslint},
    rules: {'@typescript-eslint/no-unused-vars': ['warn', {argsIgnorePattern: '^_'}]}
  },
  {
    files: ['**/*.ts'],
    languageOptions: {parser: tsParser},
    plugins: {'@typescript-eslint': tseslint},
    rules: {'@typescript-eslint/no-unused-vars': ['warn', {argsIgnorePattern: '^_'}]}
  },
  {
    rules: {
      'vue/multi-word-component-names': 'off',
      'vue/max-attributes-per-line': 'off',
      'vue/singleline-html-element-content-newline': 'off',
      'vue/html-closing-bracket-newline': 'off',
      'vue/html-self-closing': 'off'
    }
  }
]
