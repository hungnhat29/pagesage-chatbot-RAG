declare module '*.ttf' { const url: string; export default url }
declare module 'troika-three-text' { export function configureTextBuilder(o: { useWorker?: boolean }): void }
