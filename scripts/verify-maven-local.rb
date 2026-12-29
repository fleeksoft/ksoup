# Run after a full local publication. Only the system Ruby standard library is needed.
require "digest"
require "json"
require "yaml"

def verify_artifact(path, cli, kotlin)
  abort "Missing POM for #{path}" unless File.size?(path.sub(/\.module\z/, ".pom"))
  metadata = JSON.parse(File.read(path))
  abort "Unexpected toolchain for #{path}" unless metadata.dig("createdBy", "kotlinToolchain", "version") == cli
  variants = metadata.fetch("variants")
  dependencies = variants.flat_map { |v| v.fetch("dependencies", []) }
  stdlib = dependencies.select { |d| d["group"] == "org.jetbrains.kotlin" && d["module"] == "kotlin-stdlib" }
  abort "Unexpected Kotlin version in #{path}" unless stdlib.map { |d| d.dig("version", "requires") }.uniq == [kotlin]
  files = variants.flat_map { |v| v.fetch("files", []) }.uniq
  abort "Missing binaries in #{path}" unless files.any? { |file| !file.fetch("name").end_with?("-sources.jar") }
  abort "Missing sources in #{path}" unless files.any? { |file| file.fetch("name").end_with?("-sources.jar") }
  files.each do |file|
    binary = File.expand_path(file.fetch("url"), File.dirname(path))
    abort "Invalid artifact #{binary}" unless Digest::SHA1.file(binary).hexdigest == file.fetch("sha1")
  end
  variants
end

Dir.chdir(File.expand_path("..", __dir__)) do
  cli = File.read("kotlin")[/^kotlin_cli_version=(\S+)$/, 1]
  kotlin = YAML.load_file("common.module-template.yaml").dig("settings", "kotlin", "version")
  settings = YAML.load_file("publishing.module-template.yaml").fetch("settings").fetch("publishing")
  group = settings.fetch("group")
  version = settings.fetch("version")
  repository = File.expand_path("~/.m2/repository/#{group.tr('.', '/')}")
  modules = YAML.load_file("project.yaml").fetch("modules")
  %w[ksoup ksoup-io ksoup-kotlinx ksoup-network ksoup-okio].each do |name|
    abort "Missing module #{name}" unless modules.include?(name)
    expected = YAML.load_file("#{name}/module.yaml").fetch("product").fetch("platforms").map(&:downcase)
    dir = "#{repository}/#{name}/#{version}"
    root = verify_artifact("#{dir}/#{name}-#{version}.module", cli, kotlin)
    targets = root.map { |v| v["available-at"] }.compact.uniq
    actual = targets.map { |t| t.fetch("module").delete_prefix("#{name}-").delete("-") }
    abort "#{name} missing #{expected - actual}, unexpected #{actual - expected}" unless expected.sort == actual.sort
    targets.each do |t|
      abort "Wrong target coordinates for #{name}" unless t["version"] == version && t["group"] == group
      verify_artifact(File.expand_path(t.fetch("url"), dir), cli, kotlin)
    end
    puts "Verified #{name} #{version} and #{targets.size} target publications"
  end
end
