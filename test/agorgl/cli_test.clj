(ns agorgl.cli-test
  (:require
   [clojure.test :refer [deftest is testing]]
   [agorgl.cli :as cli]))

(def cli-spec
  {:name "sandbox"
   :about "Manage sandboxes and volumes"
   :version "0.1.0"
   :options [{:name "--config"
              :alias "-c"
              :description "Path to config file"
              :argument "file"
              :default "~/.config/sandbox/config"}
             {:name "--verbose"
              :alias "-v"
              :description "Enable verbose logging"}]
   :subcommands [{:name "create"
                  :description "Create a new sandbox instance"
                  :options [{:name "--volume"
                             :alias "-v"
                             :description "Attach volume to sandbox"
                             :argument "volume"}]
                  :arguments [{:name "sandbox"}]}
                 {:name "list"
                  :description "List sandbox instances"}
                 {:name "run"
                  :description "Run a command inside a sandbox"
                  :arguments [{:name "sandbox"}
                              {:name "command"
                               :rest true}]}
                 {:name "enter"
                  :description "Enter a sandbox"
                  :arguments [{:name "sandbox"}]}
                 {:name "destroy"
                  :description "Destroy a sandbox instance"
                  :options [{:name "--force"
                             :description "Forcibly remove the sandbox instance"}]
                  :arguments [{:name "sandbox"}]}
                 {:name "volume"
                  :description "Manage sandbox volumes"
                  :subcommands [{:name "create"
                                 :description "Create a new sandbox volume"
                                 :arguments [{:name "volume"}
                                             {:name "path"
                                              :optional true}]}
                                {:name "list"
                                 :description "List sandbox volumes"}
                                {:name "rm"
                                 :description "Remove a sandbox volume"
                                 :arguments [{:name "volume"}]}]}]})

(deftest align-table-test
  (testing "aligns multi column table"
    (is (= ["-c,  --config <file>  Path to config file (default: ~/.config/sandbox/config)"
            "-v,  --verbose        Enable verbose logging"]
           (cli/align-table (mapv cli/option-row (:options cli-spec)))))
    (is (= ["create   Create a new sandbox instance"
            "list     List sandbox instances"
            "run      Run a command inside a sandbox"
            "enter    Enter a sandbox"
            "destroy  Destroy a sandbox instance"
            "volume   Manage sandbox volumes"]
           (cli/align-table (mapv cli/command-row (:subcommands cli-spec)))))))

(deftest indent-lines-test
  (testing "indents lines"
    (is (= ["  -c,  --config <file>  Path to config file (default: ~/.config/sandbox/config)"
            "  -v,  --verbose        Enable verbose logging"]
           (cli/indent-lines 2 (cli/align-table (mapv cli/option-row (:options cli-spec))))))))

(deftest usage-test
  (testing "generates usage line"
    (is (= "sandbox [command] [options]"
           (cli/usage cli-spec nil)))
    (is (= "sandbox create [options] <sandbox>"
           (cli/usage cli-spec ["create"])))
    (is (= "sandbox volume [command] [options]"
           (cli/usage cli-spec ["volume"])))
    (is (= "sandbox volume create [options] <volume> [path]"
           (cli/usage cli-spec ["volume" "create"])))))

(deftest help-test
  (testing "generates help lines"
    (is (= ["Manage sandboxes and volumes"
            ""
            "Usage:"
            "  sandbox [command] [options]"
            ""
            "Commands:"
            "  create   Create a new sandbox instance"
            "  list     List sandbox instances"
            "  run      Run a command inside a sandbox"
            "  enter    Enter a sandbox"
            "  destroy  Destroy a sandbox instance"
            "  volume   Manage sandbox volumes"
            ""
            "Options:"
            "  -c,  --config <file>  Path to config file (default: ~/.config/sandbox/config)"
            "  -v,  --verbose        Enable verbose logging"]
           (cli/help cli-spec nil)))
    (is (= ["Create a new sandbox instance"
            ""
            "Usage:"
            "  sandbox create [options] <sandbox>"
            ""
            "Options:"
            "  -c,  --config <file>    Path to config file (default: ~/.config/sandbox/config)"
            "  -v,  --verbose          Enable verbose logging"
            "  -v,  --volume <volume>  Attach volume to sandbox"]
           (cli/help cli-spec ["create"])))
    (is (= ["Manage sandbox volumes"
            ""
            "Usage:"
            "  sandbox volume [command] [options]"
            ""
            "Commands:"
            "  create  Create a new sandbox volume"
            "  list    List sandbox volumes"
            "  rm      Remove a sandbox volume"
            ""
            "Options:"
            "  -c,  --config <file>  Path to config file (default: ~/.config/sandbox/config)"
            "  -v,  --verbose        Enable verbose logging"]
           (cli/help cli-spec ["volume"])))
    (is (= ["Create a new sandbox volume"
            ""
            "Usage:"
            "  sandbox volume create [options] <volume> [path]"
            ""
            "Options:"
            "  -c,  --config <file>  Path to config file (default: ~/.config/sandbox/config)"
            "  -v,  --verbose        Enable verbose logging"]
           (cli/help cli-spec ["volume" "create"])))))

(deftest parse-test
  (testing "resolves top level command"
    (is (= {:command ["list"]
            :options {}
            :arguments {}}
           (cli/parse cli-spec ["list"]))))

  (testing "resolves nested subcommand"
    (is (= {:command ["volume" "list"]
            :options {}
            :arguments {}}
           (cli/parse cli-spec ["volume" "list"]))))

  (testing "returns :missing-command error when subcommand is missing"
    (is (= {:command []
            :options {}
            :arguments {}
            :error [:missing-command]}
           (cli/parse cli-spec nil)))
    (is (= {:command ["volume"]
            :options {}
            :arguments {}
            :error [:missing-command]}
           (cli/parse cli-spec ["volume"]))))

  (testing "returns :unrecognized-command error when subcommand is invalid"
    (is (= {:command []
            :options {}
            :arguments {}
            :error [:unrecognized-command "foo"]}
           (cli/parse cli-spec ["foo"])))
    (is (= {:command ["volume"]
            :options {}
            :arguments {}
            :error [:unrecognized-command "foo"]}
           (cli/parse cli-spec ["volume" "foo"]))))

  (testing "parses global option"
    (is (= {:command ["list"]
            :options {:verbose true}
            :arguments {}}
           (cli/parse cli-spec ["--verbose" "list"])))
    (is (= {:command ["list"]
            :options {:verbose true}
            :arguments {}}
           (cli/parse cli-spec ["list" "--verbose"])))
    (is (= {:command ["volume" "list"]
            :options {:verbose true}
            :arguments {}}
           (cli/parse cli-spec ["--verbose" "volume" "list"])))
    (is (= {:command ["volume" "list"]
            :options {:verbose true}
            :arguments {}}
           (cli/parse cli-spec ["volume" "list" "--verbose"]))))

  (testing "parses local option"
    (is (= {:command ["destroy"]
            :options {:force true}
            :arguments {:sandbox "test"}}
           (cli/parse cli-spec ["destroy" "test" "--force"]))))

  (testing "parses both global and local options"
    (is (= {:command ["destroy"]
            :options {:verbose true
                      :force true}
            :arguments {:sandbox "test"}}
           (cli/parse cli-spec ["--verbose" "destroy" "test" "--force"])))
    (is (= {:command ["destroy"]
            :options {:verbose true
                      :force true}
            :arguments {:sandbox "test"}}
           (cli/parse cli-spec ["destroy" "test" "--verbose" "--force"]))))

  (testing "parses option with argument"
    (is (= {:command ["list"]
            :options {:config "foo"}
            :arguments {}}
           (cli/parse cli-spec ["--config" "foo" "list"])))
    (is (= {:command ["list"]
            :options {:config "foo"}
            :arguments {}}
           (cli/parse cli-spec ["list" "--config" "foo"]))))

  (testing "parses option alias"
    (is (= {:command ["list"]
            :options {:verbose true}
            :arguments {}}
           (cli/parse cli-spec ["list" "-v"])))
    (is (= {:command ["list"]
            :options {:config "foo"}
            :arguments {}}
           (cli/parse cli-spec ["-c" "foo" "list"]))))

  (testing "returns :unexpected-option error when option is undefined"
    (is (= {:command ["list"]
            :options {}
            :arguments {}
            :error [:unexpected-option "--foo"]}
           (cli/parse cli-spec ["list" "--foo"]))))

  (testing "returns :missing-option-argument error when option argument is missing"
    (is (= {:command []
            :options {}
            :arguments {}
            :error [:missing-option-argument "--config"]}
           (cli/parse cli-spec ["--config"])))
    (is (= {:command []
            :options {}
            :arguments {}
            :error [:missing-option-argument "--config"]}
           (cli/parse cli-spec ["--config" "--verbose"]))))

  (testing "binds arguments"
    (is (= {:command ["enter"]
            :options {}
            :arguments {:sandbox "test"}}
           (cli/parse cli-spec ["enter" "test"])))
    (is (= {:command ["volume" "rm"]
            :options {}
            :arguments {:volume "test"}}
           (cli/parse cli-spec ["volume" "rm" "test"]))))

  (testing "returns :missing-argument error when argument is missing"
    (is (= {:command ["enter"]
            :options {}
            :arguments {}
            :error [:missing-argument "sandbox"]}
           (cli/parse cli-spec ["enter"]))))

  (testing "returns :unexpected-argument error when argument is undefined"
    (is (= {:command ["enter"]
            :options {}
            :arguments {:sandbox "test"}
            :error [:unexpected-argument "foo"]}
           (cli/parse cli-spec ["enter" "test" "foo"]))))

  (testing "binds rest arguments"
    (is (= {:command ["run"]
            :options {}
            :arguments {:sandbox "test"
                        :command ["/bin/sh" "-c" "echo hi"]}}
           (cli/parse cli-spec ["run" "test" "/bin/sh" "-c" "echo hi"]))))

  (testing "binds optional arguments"
    (is (= {:command ["volume" "create"]
            :options {}
            :arguments {:volume "test"
                        :path "~/.local/share/volumes/test"}}
           (cli/parse cli-spec ["volume" "create" "test" "~/.local/share/volumes/test"]))))

  (testing "handles both arguments and options"
    (is (= {:command ["create"]
            :options {:volume "bar"}
            :arguments {:sandbox "foo"}}
           (cli/parse cli-spec ["create" "foo" "--volume" "bar"])))
    (is (= {:command ["create"]
            :options {:volume "bar"}
            :arguments {:sandbox "foo"}}
           (cli/parse cli-spec ["create" "--volume" "bar" "foo"])))))
