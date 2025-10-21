export interface NFCReaderPlugin {
  echo(options: { value: string }): Promise<{ value: string }>;
}
