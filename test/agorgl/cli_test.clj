(ns agorgl.cli-test
  (:require
   [clojure.test :refer [deftest is testing]]
   [agorgl.cli :as sut])) ; system under test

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

(deftest a-test
  (testing "passes sample test"
    (is (= 4 (+ 2 2)))))
